package com.social_navigator_ar.admin.parser;

import com.social_navigator_ar.admin.model.ImportRun;
import com.social_navigator_ar.admin.model.ImportedVacancy;
import com.social_navigator_ar.admin.model.ImportedVacancy.Status;
import com.social_navigator_ar.admin.repository.ImportRunRepository;
import com.social_navigator_ar.admin.repository.ImportedVacancyRepository;
import com.social_navigator_ar.admin.service.AdminNotificationService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Оркестратор: обходит каталоги Профи.ру, убирает дубли, оценивает релевантность (правила + ЯндексGPT)
 * и сохраняет кандидатов.
 *
 * СОХРАНЕНИЕ ПО ХОДУ РАБОТЫ: каждый найденный кандидат оценивается и записывается в базу сразу, а не в конце
 * запуска. Если парсер или сервер аварийно остановится, всё найденное к этому моменту уже в базе; незавершённый
 * запуск при следующем старте помечается как «ПРЕРВАН» (см. markInterruptedRuns).
 *
 * ЗАЩИТА ОТ ДУБЛЕЙ: каждая найденная запись (в т.ч. отсеянная) хранится в imported_vacancies с уникальным
 * ключом (source, external_id). Кандидат с таким ключом при следующем запуске пропускается ещё до обращения
 * к ИИ, поэтому админ второй раз его не увидит, а токены не тратятся.
 */
@Service
public class ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportService.class);

    private final ParserProperties props;
    private final ProfiScraper profi;
    private final YandexGptClient gpt;
    private final ImportedVacancyRepository vacancies;
    private final ImportRunRepository runs;
    private final AdminNotificationService notifications;

    /** Сколько ошибок ИИ подряд терпим, прежде чем отключить его до конца запуска (не жечь лимит и время впустую). */
    private static final int MAX_AI_FAIL_STREAK = 3;

    private final ImportProgress progress = new ImportProgress();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "import-parser");
        t.setDaemon(true);
        return t;
    });

    /** Текущий запуск (для аварийного закрытия при остановке сервера). */
    private volatile Ctx currentCtx;

    public ImportService(ParserProperties props, ProfiScraper profi, YandexGptClient gpt,
                         ImportedVacancyRepository vacancies, ImportRunRepository runs,
                         AdminNotificationService notifications) {
        this.notifications = notifications;
        this.props = props;
        this.profi = profi;
        this.gpt = gpt;
        this.vacancies = vacancies;
        this.runs = runs;
    }

    public boolean isRunning() { return running.get(); }

    /** Живая статистика текущего запуска (для страницы администратора). */
    public ImportProgress getProgress() { return progress; }

    /** Каталоги для выбора при ручном запуске (человеческие названия). */
    public List<ProfiCatalogs.Catalog> catalogs() {
        return ProfiCatalogs.of(props.getProfi().getRootUrls());
    }

    public boolean isKnownCatalog(String key) {
        return ProfiCatalogs.find(props.getProfi().getRootUrls(), key).isPresent();
    }

    /** Ночной запуск: все каталоги. */
    public boolean startAsync(String trigger) { return startAsync(trigger, null); }

    /**
     * Запуск в фоне. catalogKey == null — все каталоги (ночью); иначе ровно один каталог (ручной запуск,
     * чтобы парсер не работал слишком долго). false — парсер уже выполняется.
     */
    public boolean startAsync(String trigger, String catalogKey) {
        if (!running.compareAndSet(false, true)) return false;
        progress.begin(trigger);
        executor.submit(() -> {
            try {
                execute(trigger, catalogKey);
            } finally {
                currentCtx = null;
                progress.end();
                running.set(false);
            }
        });
        return true;
    }

    /** Состояние одного запуска: счётчики, ИИ, заметки, отчёт. */
    private static final class Ctx {
        final ImportRun run;
        final ParserReport report;
        final List<String> notes = new ArrayList<>();
        boolean aiOn;
        int aiCalls, aiFailStreak, processed, fetched;
        Ctx(ImportRun run, ParserReport report) { this.run = run; this.report = report; }
    }

    // ---------- основной алгоритм ----------

    private void execute(String trigger, String catalogKey) {
        ImportRun run = new ImportRun();
        run.setTriggerType(trigger);
        run = runs.save(run);

        List<String> roots;
        String catalogsText;
        if (catalogKey == null) {
            roots = props.getProfi().getRootUrls();
            catalogsText = "все (" + roots.size() + ")";
        } else {
            ProfiCatalogs.Catalog c = ProfiCatalogs.find(props.getProfi().getRootUrls(), catalogKey).orElse(null);
            roots = c == null ? List.of() : List.of(c.url());
            catalogsText = c == null ? "не найден" : c.title();
        }

        ParserReport report = new ParserReport(trigger, catalogsText, props.getProfi().getReportDir());
        Ctx ctx = new Ctx(run, report);
        ctx.aiOn = gpt.isAvailable();
        currentCtx = ctx;
        boolean sourceUnavailable = false;   // Профи.ру не открылся по сети: это ошибка, а не «ничего нового»

        try {
            if (props.getProfi().isEnabled() && !roots.isEmpty()) {
                progress.stage("Профи.ру: сбор профилей");
                ProfiScraper.Result r = profi.scrape(
                        id -> vacancies.existsBySourceAndExternalId("PROFI", id), progress, roots, report,
                        cand -> processCandidate(cand, ctx),
                        this::saveRejectedStub);
                ctx.notes.addAll(r.warnings());
                sourceUnavailable = r.unavailable();
            }

            // Метки у прежних карточек, которые появились до того, как ИИ начал их ставить
            if (ctx.aiOn && ctx.aiCalls < props.getYandex().getMaxCallsPerRun()) {
                ctx.aiCalls += backfillTags(props.getYandex().getMaxCallsPerRun() - ctx.aiCalls);
            }
            run.setStatus(sourceUnavailable ? "ERROR" : "OK");
        } catch (Exception e) {
            log.error("Ошибка парсера", e);
            run.setStatus("ERROR");
            ctx.notes.add("Сбой: " + e.getMessage());
        }

        finishRun(ctx, run.getStatus());
    }

    /** Закрывает запуск: итоговые счётчики, время окончания, отчёт разработчика. */
    private void finishRun(Ctx ctx, String status) {
        ImportRun run = ctx.run;
        run.setFetched(ctx.fetched);
        run.setOpened(progress.getOpened());
        run.setAiCalls(Math.max(ctx.aiCalls, progress.getAiCalls()));
        run.setStatus(status);
        run.setMessage(cut(String.join(" | ", ctx.notes), 990));
        run.setFinishedAt(LocalDateTime.now());
        runs.save(run);
        ctx.report.finish(status);
        try {
            notifications.record("IMPORT_RUN", "Парсер завершил запуск: добавлено кандидатов " + run.getAdded()
                    + ", отсеяно " + run.getRejected());
        } catch (Exception ignored) { }
        log.info("Парсер завершён: статус {}, найдено {}, добавлено {}, отсеяно {}, повторов {}",
                status, run.getFetched(), run.getAdded(), run.getRejected(), run.getDuplicates());
    }

    /** Промежуточное сохранение счётчиков запуска (чтобы при аварии в базе были актуальные цифры). */
    private void touchRun(Ctx ctx) {
        if (++ctx.processed % 5 != 0) return;
        try {
            ctx.run.setFetched(ctx.fetched);
            ctx.run.setOpened(progress.getOpened());
            ctx.run.setAiCalls(Math.max(ctx.aiCalls, progress.getAiCalls()));
            runs.save(ctx.run);
        } catch (Exception e) {
            log.debug("Промежуточное сохранение запуска: {}", e.getMessage());
        }
    }

    /** Окончательно отклонённый при проверке профиль запоминаем, чтобы не открывать его заново каждую ночь. */
    private void saveRejectedStub(String externalId, String reason) {
        if (vacancies.existsBySourceAndExternalId("PROFI", externalId)) return;
        ImportedVacancy rej = new ImportedVacancy();
        rej.setSource("PROFI");
        rej.setExternalId(externalId);
        rej.setTitle("(отклонён при проверке профиля)");
        rej.setStatus(Status.AUTO_REJECTED);
        rej.setRejectReason(cut(reason == null ? "регион не подтверждён / скрытый профиль" : reason, 190));
        try { vacancies.save(rej); } catch (DataIntegrityViolationException ignored) { }
    }

    /** Оценка одного найденного кандидата и немедленная запись в базу. Вызывается из парсера по ходу обхода. */
    private void processCandidate(Candidate c, Ctx ctx) {
        long t0 = System.nanoTime();
        long aiMs = 0;
        ImportRun run = ctx.run;
        ctx.fetched++;

        // 1. ДЕДУПЛИКАЦИЯ — до любых дорогих операций
        if (vacancies.existsBySourceAndExternalId(c.source(), c.externalId())) {
            run.setDuplicates(run.getDuplicates() + 1);
            touchRun(ctx);
            return;
        }

        ImportedVacancy v = new ImportedVacancy();
        v.setSource(c.source());
        v.setExternalId(c.externalId());
        v.setTitle(cut(c.title(), 290));
        v.setPersonName(cut(c.personName(), 290));
        v.setCity(cut(c.city(), 190));
        v.setSnippet(cut(c.text(), 1400));
        v.setSourceUrl(cut(c.url(), 990));
        v.setSection(cut(c.section(), 55));

        // 1б. РЕГИОН — последняя линия защиты: только Астрахань и Астраханская область.
        String regionProblem = regionProblem(c);
        if (regionProblem != null) {
            v.setStatus(Status.AUTO_REJECTED);
            v.setRejectReason(cut(regionProblem, 190));
            saveResult(v, false, run);
            ctx.report.eval(c.externalId(), (System.nanoTime() - t0) / 1_000_000, 0, "отклонён: регион");
            touchRun(ctx);
            return;
        }

        // 2. ПРАВИЛА (бесплатно).
        //    headline = самоописание (квалификация + начало «О себе») — по нему определяется профессия.
        String text = c.text() == null ? "" : c.text();
        String headline = ParserCriteria.buildHeadline(c.source(), c.title(), text);
        ParserCriteria.RuleResult rr = text.trim().length() < 40
                ? new ParserCriteria.RuleResult(null, 0, 0, false, "слишком мало текста")
                : ParserCriteria.evaluate(headline, c.title() + " " + text, c.section());
        int score = rr.score();
        String category = rr.category();
        List<String> aiTags = List.of();
        String aiTitle = null;
        boolean relevant = score > 0;
        boolean aiDecided = false;

        // 3. ИИ — только для тех, кто прошёл правила.
        //    Психологов (rr.autoPass) ИИ не может отсеять: они берутся "как есть".
        if (relevant && ctx.aiOn && ctx.aiCalls < props.getYandex().getMaxCallsPerRun()) {
            long a0 = System.nanoTime();
            try {
                YandexGptClient.Verdict verdict = gpt.evaluate(c);
                ctx.aiCalls++;
                ctx.aiFailStreak = 0;
                progress.aiCall();
                aiDecided = true;
                if (rr.autoPass()) {
                    relevant = true;
                    score = Math.max(score, verdict.score());
                } else {
                    relevant = verdict.relevant();
                    score = verdict.score();
                    if (verdict.category() != null && !verdict.category().equals("null")) {
                        category = verdict.category();
                    }
                }
                aiTags = verdict.tags();
                aiTitle = verdict.title();
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                ctx.notes.add("ИИ: запуск прерван");
                ctx.aiOn = false;
            } catch (Exception e) {
                ctx.notes.add("ИИ: " + e.getMessage());
                log.warn("YandexGPT: {}", e.getMessage());
                ctx.aiFailStreak++;
                if (ctx.aiFailStreak >= MAX_AI_FAIL_STREAK) {
                    ctx.aiOn = false;
                    ctx.notes.add("ИИ отключён до конца запуска: " + MAX_AI_FAIL_STREAK + " ошибки подряд");
                }
                // оставляем оценку по правилам
            }
            aiMs = (System.nanoTime() - a0) / 1_000_000;
        }

        v.setCategory(category);
        v.setRelevance(Math.max(0, Math.min(100, score)));
        v.setAiTags(aiTags.isEmpty() ? null : cut(String.join(",", aiTags), 390));
        if (aiTitle != null && !aiTitle.isBlank()) v.setTitle(cut(aiTitle, 290));   // короткое название от ИИ
        boolean show = relevant && score >= props.getMinScore();
        v.setStatus(show ? Status.NEW : Status.AUTO_REJECTED);
        if (!show) {   // причина отсева — для отладки (смотрится SQL-запросом, на страницу не выводится)
            String why;
            if (rr.grayZone() && !aiDecided) why = "серая зона: ИИ недоступен или не вызывался";
            else if (rr.reason() != null && !rr.grayZone()) why = rr.reason();
            else if (!relevant) why = "ИИ: не подходит (оценка " + score + ")";
            else why = "оценка " + score + " ниже порога " + props.getMinScore();
            v.setRejectReason(cut(why, 190));
        }
        saveResult(v, show, run);
        ctx.report.eval(c.externalId(), (System.nanoTime() - t0) / 1_000_000, aiMs,
                show ? "добавлен (оценка " + score + ")" : "отсеян: " + v.getRejectReason());
        touchRun(ctx);
    }

    /**
     * Запуски, не получившие времени окончания, — это остановка сервера или аварийное закрытие посреди работы.
     * Кандидаты, найденные до этого, уже в базе; запуск просто помечается как прерванный.
     */
    @PostConstruct
    void markInterruptedRuns() {
        try {
            for (ImportRun r : runs.findByFinishedAtIsNull()) {
                r.setStatus("INTERRUPTED");
                r.setFinishedAt(LocalDateTime.now());
                r.setMessage("Прерван (остановка или перезапуск сервера); найденные кандидаты сохранены");
                runs.save(r);
                log.warn("Незавершённый запуск парсера #{} помечен как прерванный", r.getId());
            }
        } catch (Exception e) {
            log.warn("Проверка незавершённых запусков: {}", e.getMessage());
        }
    }

    /** Штатная остановка сервера во время работы парсера: фиксируем запуск и отчёт. */
    @PreDestroy
    void onShutdown() {
        Ctx ctx = currentCtx;
        if (ctx == null) return;
        try {
            ctx.notes.add("Сервер остановлен во время работы парсера");
            finishRun(ctx, "INTERRUPTED");
        } catch (Exception e) {
            log.warn("Закрытие запуска при остановке: {}", e.getMessage());
        }
    }

    /**
     * Дозаполняет метки ИИ у карточек, у которых их нет (например, найденных до появления меток).
     * Тратит не больше {@code budget} запросов; после 3 ошибок подряд останавливается. Если ИИ не вернул ни одной
     * метки, ставится пустая строка — чтобы не спрашивать одну и ту же карточку при каждом запуске.
     * Ошибки только в журнале сервера.
     */
    private int backfillTags(int budget) {
        List<ImportedVacancy> missing = vacancies.findByStatusNotInAndAiTagsIsNull(
                List.of(Status.AUTO_REJECTED, Status.DISMISSED));
        if (missing.isEmpty()) return 0;
        progress.stage("Метки ИИ для прежних карточек");
        progress.setCandidates(missing.size());
        int calls = 0, failStreak = 0;
        for (ImportedVacancy v : missing) {
            if (calls >= budget) break;
            progress.candidateProcessed();
            String text = v.getSnippet();
            if (text == null || text.trim().length() < 40) continue;
            try {
                YandexGptClient.Verdict verdict = gpt.evaluate(new Candidate(v.getSource(), v.getExternalId(),
                        v.getTitle(), v.getPersonName(), v.getCity(), text, v.getSourceUrl(), v.getSection()));
                calls++;
                failStreak = 0;
                progress.aiCall();
                v.setAiTags(verdict.tags().isEmpty() ? "" : cut(String.join(",", verdict.tags()), 390));
                vacancies.save(v);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                log.warn("Метки ИИ для карточки {}: {}", v.getId(), e.getMessage());
                if (++failStreak >= MAX_AI_FAIL_STREAK) break;
            }
        }
        return calls;
    }

    private void saveResult(ImportedVacancy v, boolean show, ImportRun run) {
        try {
            vacancies.save(v);
            if (show) run.setAdded(run.getAdded() + 1);
            else run.setRejected(run.getRejected() + 1);
        } catch (DataIntegrityViolationException dup) {
            run.setDuplicates(run.getDuplicates() + 1);   // успели добавить параллельно
        }
    }

    /** Финальная проверка региона: адрес обязан быть подтверждён как астраханский (иначе отказ). */
    private static String regionProblem(Candidate c) {
        return ParserCriteria.isAstrakhanAddress(c.city()) ? null
                : "регион не подтверждён: «" + c.city() + "»";
    }

    // ---------- ТЕСТОВЫЕ ДАННЫЕ ----------

    /**
     * ====== ТЕСТОВЫЕ ДАННЫЕ ======
     * Работает только при parser.demo-mode=true и пустой таблице.
     * Чтобы убрать: поставьте parser.demo-mode=false и удалите записи
     * с source='DEMO' (delete from imported_vacancies where source='DEMO';),
     * либо целиком удалите этот метод и @PostConstruct.
     */
    @PostConstruct
    void seedDemo() {
        if (!props.isDemoMode() || vacancies.count() > 0) return;
        demo("psychological", "Нейропсихолог", "Анна К.", "Астрахань",
                "Детский нейропсихолог, работаю с детьми с ЗПР, РАС и СДВГ. Диагностика и коррекционные занятия, очно в Астрахани.",
                "дети,ЗПР,РАС,СДВГ,очно", 92, "https://profi.ru/example/demo-1");
        demo("educational", "Логопед-дефектолог", "Мария С.", "Астрахань, Кировский р-н",
                "Постановка звуков, работа с алалией и дизартрией, занятия с детьми с ОВЗ и ДЦП.",
                "дети,ОВЗ,ДЦП,постановка звуков", 88, "https://profi.ru/example/demo-2");
        demo("legal", "Юрист по вопросам инвалидности", "Игорь П.", "Астрахань",
                "Помощь в оформлении инвалидности, обжалование решений МСЭ, консультации по соцвыплатам.",
                "инвалидность,МСЭ,соцвыплаты", 74, "https://profi.ru/example/demo-3");
        demo("social", "Тьютор-сопровождающий", "Школа (пример)", "Астрахань",
                "Требуется тьютор для сопровождения учеников с ОВЗ в инклюзивных классах.",
                "ОВЗ,инклюзия,тьюторство", 81, "https://profi.ru/example/demo-4");
    }

    private void demo(String cat, String title, String name, String city, String text, String tags, int score, String url) {
        ImportedVacancy v = new ImportedVacancy();
        v.setSource("DEMO");
        v.setExternalId(url);
        v.setCategory(cat);
        v.setTitle(title);
        v.setPersonName(name);
        v.setCity(city);
        v.setSnippet(text);
        v.setAiTags(tags);
        v.setRelevance(score);
        v.setSourceUrl(url);
        v.setStatus(Status.NEW);
        vacancies.save(v);
    }

    private static String cut(String s, int n) {
        if (s == null) return null;
        return s.length() <= n ? s : s.substring(0, n);
    }
}
