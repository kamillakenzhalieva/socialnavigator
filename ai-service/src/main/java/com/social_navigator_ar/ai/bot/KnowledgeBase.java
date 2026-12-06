package com.social_navigator_ar.ai.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * База знаний для чат-бота (RAG: поиск нужных фрагментов → передача их нейросети).
 *
 * ЧТО В БАЗЕ: все организации и специалисты с карты (из БД), вопросы-ответы и пояснения о сайте.
 * КАК ИЩЕТСЯ: гибридно — (1) по ключевым словам (BM25, с упрощённой обработкой окончаний русских слов) и
 * (2) по смыслу (векторы Yandex embeddings, если заданы ключи). Если векторов нет — работает только (1).
 * КОГДА ОБНОВЛЯЕТСЯ: при старте приложения, каждые 10 минут и сразу, если база устарела. Векторы кэшируются в
 * таблице bot_embedding и пересчитываются только для изменившихся записей.
 */
@Service
public class KnowledgeBase {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBase.class);

    /** type: faq | site | org. */
    public record Chunk(String key, String type, String title, String text, String hash) { }
    public record Hit(Chunk chunk, double score) { }

    private static final Set<String> STOP = Set.of(
            "и", "в", "во", "на", "с", "со", "по", "к", "о", "об", "от", "до", "за", "из", "у", "а", "но", "или", "что", "как",
            "это", "для", "не", "ли", "же", "бы", "то", "все", "всё", "мне", "мой", "моя", "мое", "моё", "можно", "есть", "где",
            "какие", "какой", "какая", "про", "при", "ну", "да", "нет", "ты", "вы", "я", "мы", "он", "она", "они", "его", "ее",
            "её", "их", "там", "тут", "так", "уже", "еще", "ещё", "очень", "хочу", "нужно", "нужен", "нужна", "подскажите",
            "подскажи", "пожалуйста", "расскажи", "расскажите", "найти", "ищу", "подобрать");
    private static final Map<String, String> CATEGORY_TITLES = Map.of(
            "educational", "образовательные услуги", "social", "социальные услуги", "medical", "медицинские услуги",
            "legal", "юридические услуги", "psychological", "психологические услуги", "commercial", "услуги на коммерческой основе");
    private static final double K1 = 1.5, B = 0.75;
    private static final long STALE_MS = 10 * 60_000L;

    private final MarkerSource markers;
    private final BotEmbeddingRepository embeddings;
    private final YandexLlmClient llm;

    private volatile List<Chunk> chunks = List.of();
    private volatile List<Map<String, Integer>> termFreq = List.of();
    private volatile List<Set<String>> titleStems = List.of();
    private volatile Map<String, Integer> docFreq = Map.of();
    private volatile double avgLen = 1;
    private volatile Map<String, double[]> vectors = Map.of();
    private volatile long builtAt = 0;

    public KnowledgeBase(MarkerSource markers, BotEmbeddingRepository embeddings, YandexLlmClient llm) {
        this.markers = markers;
        this.embeddings = embeddings;
        this.llm = llm;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        Thread t = new Thread(this::reindexSafely, "bot-kb-init");
        t.setDaemon(true);
        t.start();
    }

    @Scheduled(fixedDelay = STALE_MS, initialDelay = STALE_MS)
    public void scheduled() { reindexSafely(); }

    public int size() { return chunks.size(); }

    private void reindexSafely() {
        try { reindex(); } catch (Exception e) { log.warn("База знаний бота: не удалось обновить: {}", e.getMessage()); }
    }

    /** Полная пересборка базы знаний. */
    public synchronized void reindex() {
        List<Chunk> list = new ArrayList<>();
        int i = 0;
        for (SiteKnowledge.Faq f : SiteKnowledge.FAQ) {
            list.add(chunk("faq:" + (i++), "faq", f.question(), "Вопрос: " + f.question() + " Ответ: " + f.answer()));
        }
        i = 0;
        for (String g : SiteKnowledge.GUIDE) list.add(chunk("site:" + (i++), "site", "О сайте", g));
        List<MarkerSource.MarkerInfo> published = markers.published();
        for (MarkerSource.MarkerInfo m : published) {
            if (m.name() == null || m.name().isBlank()) continue;
            list.add(chunk("org:" + m.id(), "org", m.name().trim(), describe(m)));
        }
        // Сводный фрагмент: количество организаций — чтобы бот отвечал на «сколько организаций»
        list.add(chunk("site:org-count", "site", "Количество организаций на карте",
                "Сейчас на карте опубликовано организаций и специалистов: " + published.size() + ". "
                        + "Список меняется: администраторы и поставщики добавляют и обновляют точки. "
                        + "Чтобы увидеть все, откройте карту на главной странице сервиса «Социальный навигатор»."));
        list.add(chunk("site:filters", "site", "Фильтры карты: услуги и возраст",
                "На главной карте слева есть фильтры. Виды услуг: образовательные, социальные, медицинские, "
                        + "юридические, психологические, услуги на коммерческой основе. "
                        + "Возрастные группы: 0–3, 4–6, 7–12, 13–17, 18–23, 24 и старше. "
                        + "Можно выбрать несколько. После выбора на карте остаются только подходящие метки. "
                        + "В карточке организации указаны: название, адрес, телефон, email, вид услуги, возраст, фото, "
                        + "счётчик просмотров, отзывы; у части организаций есть отдельная страница (лендинг)."));
        list.add(chunk("site:card-fields", "site", "Что указано в карточке организации",
                "В карточке на карте: название, адрес или формат работы, телефон, email, категория услуги (diagnosis), "
                        + "возрастные группы, одно или несколько фото, число просмотров, отзывы с оценками. "
                        + "Если у организации есть лендинг — ссылка «Подробнее об организации» ведёт на /pages/{slug}."));
        buildLexicalIndex(list);
        this.builtAt = System.currentTimeMillis();
        log.info("База знаний бота собрана: {} фрагментов", list.size());
        buildVectors(list);
    }

    private static String describe(MarkerSource.MarkerInfo m) {
        StringBuilder sb = new StringBuilder("Организация или специалист: ").append(m.name().trim()).append(". ");
        if (notBlank(m.address())) sb.append("Адрес / формат работы: ").append(m.address().trim()).append(". ");
        if (notBlank(m.diagnosis())) {
            String d = m.diagnosis().trim();
            sb.append("Вид услуги (фильтр на карте): ").append(CATEGORY_TITLES.getOrDefault(d.toLowerCase(Locale.ROOT), d)).append(". ");
            sb.append("Специализация / диагноз в карточке: ").append(d).append(". ");
        }
        if (notBlank(m.age())) sb.append("Возрастные группы (фильтр на карте): ").append(m.age().trim()).append(". ");
        if (notBlank(m.phone())) sb.append("Телефон: ").append(m.phone().trim()).append(". ");
        if (notBlank(m.email())) sb.append("Email: ").append(m.email().trim()).append(". ");
        if (m.views() != null) sb.append("Просмотров карточки: ").append(m.views()).append(". ");
        if (notBlank(m.reviewsSummary())) sb.append("Отзывы пользователей: ").append(m.reviewsSummary().trim()).append(". ");
        if (notBlank(m.landingSlug())) {
            sb.append("Есть страница организации (лендинг): /pages/").append(m.landingSlug().trim()).append(". ");
            if (notBlank(m.landingText())) {
                String lt = m.landingText().trim().replaceAll("\s+", " ");
                if (lt.length() > 900) lt = lt.substring(0, 900) + "…";
                sb.append("Содержание страницы организации: ").append(lt).append(". ");
            }
        }
        return sb.toString().trim();
    }

    private static boolean notBlank(String s) { return s != null && !s.isBlank(); }

    private static Chunk chunk(String key, String type, String title, String text) {
        return new Chunk(key, type, title, text, sha256(text));
    }

    // ---------------------------------------------------------------- лексический индекс (BM25)

    private void buildLexicalIndex(List<Chunk> list) {
        List<Map<String, Integer>> tfs = new ArrayList<>();
        List<Set<String>> titles = new ArrayList<>();
        Map<String, Integer> df = new HashMap<>();
        double total = 0;
        for (Chunk c : list) {
            Map<String, Integer> tf = new HashMap<>();
            List<String> tokens = tokens(c.title() + " " + c.text());
            for (String t : tokens) tf.merge(t, 1, Integer::sum);
            for (String t : tf.keySet()) df.merge(t, 1, Integer::sum);
            tfs.add(tf);
            titles.add(new HashSet<>(tokens(c.title())));
            total += tokens.size();
        }
        this.termFreq = tfs;
        this.titleStems = titles;
        this.docFreq = df;
        this.avgLen = list.isEmpty() ? 1 : Math.max(1, total / list.size());
        this.chunks = list;
    }

    static List<String> tokens(String s) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (String w : s.toLowerCase(Locale.ROOT).replace('ё', 'е').split("[^\\p{L}\\p{Nd}]+")) {
            if (w.length() < 2 || STOP.contains(w)) continue;
            out.add(stem(w));
        }
        return out;
    }

    /** Упрощённая «основа» русского слова: отбрасываем 1–2 гласные/«й»/«ь» на конце и обрезаем до 6 букв. */
    static String stem(String w) {
        String r = w;
        if (r.length() >= 5) {
            int cut = 0;
            while (cut < 2 && r.length() - cut > 4 && "аяыиоеуюйьъэ".indexOf(r.charAt(r.length() - 1 - cut)) >= 0) cut++;
            r = r.substring(0, r.length() - cut);
        }
        return r.length() > 6 ? r.substring(0, 6) : r;
    }

    // ---------------------------------------------------------------- векторы

    private void buildVectors(List<Chunk> list) {
        if (!llm.isAvailable()) { this.vectors = Map.of(); return; }
        Map<String, double[]> map = new HashMap<>();
        int created = 0, fails = 0;
        for (Chunk c : list) {
            BotEmbedding cached = embeddings.findById(c.key()).orElse(null);
            if (cached != null && c.hash().equals(cached.getHash())) {
                double[] v = parse(cached.getVector());
                if (v != null) { map.put(c.key(), v); continue; }
            }
            if (created >= 500 || fails >= 3) continue;
            Optional<double[]> v = llm.embed(c.text(), false);
            if (v.isPresent()) {
                embeddings.save(new BotEmbedding(c.key(), c.hash(), format(v.get())));
                map.put(c.key(), v.get());
                created++;
                try { Thread.sleep(150); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
            } else {
                fails++;
            }
        }
        this.vectors = map;
        log.info("База знаний бота: векторов {} (новых {})", map.size(), created);
    }

    private static String format(double[] v) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(String.format(Locale.ROOT, "%.5f", v[i]));
        }
        return sb.toString();
    }

    private static double[] parse(String s) {
        try {
            if (s == null || s.isBlank()) return null;
            String[] parts = s.split(",");
            double[] v = new double[parts.length];
            for (int i = 0; i < parts.length; i++) v[i] = Double.parseDouble(parts[i]);
            return v;
        } catch (Exception e) {
            return null;
        }
    }

    private static double cosine(double[] a, double[] b) {
        if (a == null || b == null || a.length != b.length) return 0;
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) { dot += a[i] * b[i]; na += a[i] * a[i]; nb += b[i] * b[i]; }
        return na == 0 || nb == 0 ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    // ---------------------------------------------------------------- поиск

    /** Самые подходящие фрагменты для вопроса (до k штук); пусто — в базе знаний ответа не нашлось. */
    public List<Hit> search(String query, int k) {
        try {
            return doSearch(query, k);
        } catch (RuntimeException e) {   // например, база знаний пересобиралась в этот момент
            log.warn("Поиск по базе знаний: {}", e.getMessage());
            return List.of();
        }
    }

    private List<Hit> doSearch(String query, int k) {
        if (System.currentTimeMillis() - builtAt > STALE_MS * 2 && builtAt != 0) reindexSafely();
        List<Chunk> cs = this.chunks;
        if (cs.isEmpty() || query == null || query.isBlank()) return List.of();

        List<String> q = tokens(query).stream().distinct().toList();
        int n = cs.size();
        double[] lex = new double[n];
        double maxLex = 0;
        for (int i = 0; i < n; i++) {
            Map<String, Integer> tf = termFreq.get(i);
            double len = tf.values().stream().mapToInt(Integer::intValue).sum();
            double score = 0;
            for (String t : q) {
                Integer f = tf.get(t);
                if (f == null) continue;
                double idf = Math.log(1 + (n - docFreq.getOrDefault(t, 0) + 0.5) / (docFreq.getOrDefault(t, 0) + 0.5));
                score += idf * (f * (K1 + 1)) / (f + K1 * (1 - B + B * len / avgLen));
                if (titleStems.get(i).contains(t)) score += 0.8;   // совпадение с названием важнее
            }
            lex[i] = score;
            maxLex = Math.max(maxLex, score);
        }

        double[] qv = null;
        if (!vectors.isEmpty()) qv = llm.embed(query, true).orElse(null);

        List<Hit> hits = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Chunk c = cs.get(i);
            double cos = qv == null ? 0 : cosine(qv, vectors.get(c.key()));
            boolean lexicalOk = lex[i] >= 1.0;
            boolean semanticOk = qv != null && cos >= 0.42;
            if (!lexicalOk && !semanticOk) continue;
            double lexNorm = maxLex > 0 ? lex[i] / maxLex : 0;
            double semNorm = qv == null ? 0 : Math.max(0, Math.min(1, (cos - 0.3) / 0.5));
            double score = qv == null ? lexNorm : 0.5 * lexNorm + 0.5 * semNorm;
            hits.add(new Hit(c, score));
        }
        if (hits.isEmpty() && qv != null) {
            // Строгие пороги ничего не дали: отдаём нейросети 3 самых близких по смыслу фрагмента (с мягким порогом),
            // а она по правилам промпта сама решит, относятся ли они к вопросу.
            List<Hit> weak = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                double cos = cosine(qv, vectors.get(cs.get(i).key()));
                if (cos >= 0.30) weak.add(new Hit(cs.get(i), Math.max(0.01, (cos - 0.3) / 0.5)));
            }
            weak.sort((a, b) -> Double.compare(b.score(), a.score()));
            hits = weak.size() > 3 ? new ArrayList<>(weak.subList(0, 3)) : weak;
        }
        hits.sort((a, b) -> Double.compare(b.score(), a.score()));
        return hits.size() > k ? new ArrayList<>(hits.subList(0, k)) : hits;
    }

    private static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
