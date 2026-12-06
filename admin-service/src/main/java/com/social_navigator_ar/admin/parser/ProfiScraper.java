package com.social_navigator_ar.admin.parser;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.ElementHandle;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.Proxy;
import com.microsoft.playwright.options.WaitUntilState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Скрапер Профи.ру через Playwright (headless Chromium). ТОЛЬКО АСТРАХАНЬ И ОБЛАСТЬ.
 *
 * Алгоритм:
 *  1. Открываем СПИСОК специалистов раздела (?seamless=1&tabName=PROFILES добавляется сам).
 *  2. Собираем id профилей: из ссылок /profile/<id>, из ссылок «Связаться» (chosenProfileId=<id>)
 *     и из HTML страницы. Если на странице-списке ничего нет — запасной вариант: обычная страница раздела.
 *  3. Для каждого профиля (кроме уже известных по базе) открываем его страницу и:
 *       — проверяем, что это НАСТОЯЩИЙ профиль: есть имя специалиста («Анатолий П.») и описание.
 *         «Скрытые» объявления (показывается только «Быстрый поиск специалистов») отбрасываются;
 *       — СТРОГО проверяем регион: берём только при подтверждённом адресе Астрахани/области (строка адреса
 *         в шапке → окно «Показать на карте»); «Ленинский проспект» без города, вуз и т.п. регион не доказывают;
 *       — собираем аккуратный текст: квалификация, «О себе», образование, услуги (без отзывов).
 *  4. Имя пишем как на Профи: «Екатерина П.» (полное ФИО сокращается).
 *  5. Лимит parser.max-profiles-per-run действует НА КАЖДЫЙ раздел отдельно.
 *  6. Профили, отклонённые при открытии (не Астрахань / скрытые / без описания), возвращаются в rejectedIds —
 *     ImportService запоминает их и больше не открывает.
 *
 * В блок «Последний запуск» попадают только настоящие ошибки; диагностика и статистика — в лог.
 */
@Component
public class ProfiScraper {

    private static final Logger log = LoggerFactory.getLogger(ProfiScraper.class);

    /** unavailable = true: ни один раздел Профи.ру не открылся из-за сети (запуск надо считать ошибкой, а не «ничего нового»). */
    public record Result(List<Candidate> candidates, List<String> warnings, List<String> rejectedIds, boolean unavailable,
                         java.util.Map<String, String> rejectReasons) {
        public Result(List<Candidate> candidates, List<String> warnings, List<String> rejectedIds) {
            this(candidates, warnings, rejectedIds, false, java.util.Map.of());
        }
        public Result(List<Candidate> candidates, List<String> warnings) {
            this(candidates, warnings, List.of());
        }
    }

    /** Итог проверки одного профиля. definiteReject=true — отклонён окончательно (можно запомнить). */
    private record Inspection(Candidate candidate, boolean definiteReject, String reason) {
        Inspection(Candidate candidate, boolean definiteReject) { this(candidate, definiteReject, null); }
    }

    private static final String[] CARD_SELECTORS = {
            "[data-shmid='profileCard']",
            "[data-testid='profileCard']",
            "[class*='ProfileCard']",
            "[class*='profileCard']",
            "article[class*='card']",
            "li[class*='card']"
    };

    // ===================== ФИЛЬТР РЕГИОНА =====================
    // Названия городов/районов и правила «Астрахань / не Астрахань» лежат в ParserCriteria
    // (classifyRegion, districtOnly) — единый источник правды для парсера и ImportService.

    private static final List<String> ON_SITE_MARKERS = List.of(
            "принимает у себя", "выезд к ученику", "выезд к клиенту", "выезд", "адрес", "показать на карте");


    private static final double LAT_MIN = 45.4, LAT_MAX = 48.9, LON_MIN = 45.0, LON_MAX = 49.8;
    private static final Pattern COORD = Pattern.compile("(\\d{2}\\.\\d{4,})\\D{1,6}(\\d{2}\\.\\d{4,})");

    // id профиля: /profile/UteshevaEF/  или  ...&chosenProfileId=PukhovAA3
    private static final Pattern PROFILE_ID = Pattern.compile("/profile/([A-Za-z0-9_-]{3,})");
    // На странице-списке id лежит в параметре «…&profileId=MotoraMN» (и «chosenProfileId=…» в кнопке «Связаться»)
    private static final Pattern CHOSEN_ID = Pattern.compile("[Pp]rofileId=([A-Za-z0-9_-]{3,})");
    /** Сколько раз нажимать «Показать ещё» в одном разделе (каждый клик = +20 профилей). */
    private static final int MAX_LIST_ROUNDS = 60;

    /** Имя специалиста в формате Профи: «Анатолий П.» или полное «Екатерина Петровна Преображенская». */
    private static final Pattern NAME = Pattern.compile(
            "^[А-ЯЁ][а-яё]+(?:-[А-ЯЁ][а-яё]+)?\\s+(?:[А-ЯЁ]\\.|[А-ЯЁ][а-яё]+(?:-[А-ЯЁ][а-яё]+)?)(?:\\s+[А-ЯЁ][а-яё]+)?$");

    private final ParserProperties props;

    public ProfiScraper(ParserProperties props) {
        this.props = props;
    }

    /**
     * @param alreadyKnown true, если профиль уже есть в базе — тогда он не открывается.
     * @param roots        адреса каталогов, которые нужно обойти (ночью — все, при ручном запуске — один)
     * @param report       отчёт разработчика о времени (профили, каталоги)
     * @param onCandidate  вызывается СРАЗУ, как только найден подходящий кандидат — ImportService тут же оценивает
     *                     и сохраняет его в базу, поэтому при аварийном завершении найденное не теряется
     * @param onRejected   вызывается сразу для окончательно отклонённого профиля (id, причина)
     */
    public Result scrape(Predicate<String> alreadyKnown, ImportProgress progress, List<String> roots,
                         ParserReport report, java.util.function.Consumer<Candidate> onCandidate,
                         java.util.function.BiConsumer<String, String> onRejected) {
        List<Candidate> out = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> rejected = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        Stats st = new Stats(progress, report, onCandidate, onRejected);
        boolean unavailable = false;
        regionDumps = 0;

        try (Playwright playwright = Playwright.create()) {
            ParserProperties.Profi pp = props.getProfi();
            BrowserType.LaunchOptions lo = new BrowserType.LaunchOptions().setHeadless(pp.isHeadless()).setSlowMo(50.0);
            List<String> args = new ArrayList<>(List.of("--disable-blink-features=AutomationControlled"));
            args.addAll(pp.getBrowserArgs());
            lo.setArgs(args);
            if (!pp.getBrowserChannel().isBlank()) lo.setChannel(pp.getBrowserChannel());
            if (!pp.getProxy().isBlank()) {
                Proxy px = new Proxy(pp.getProxy());
                if (!pp.getProxyUsername().isBlank()) px.setUsername(pp.getProxyUsername()).setPassword(pp.getProxyPassword());
                lo.setProxy(px);
            }
            Browser browser = playwright.chromium().launch(lo);

            BrowserContext context = browser.newContext(new Browser.NewContextOptions()
                    .setUserAgent(props.getProfi().getUserAgent())
                    .setLocale("ru-RU")
                    .setViewportSize(1366, 900));

            context.setDefaultNavigationTimeout(pp.getNavigationTimeoutMs());
            context.addInitScript(
                    "Object.defineProperty(navigator, 'webdriver', { get: () => undefined });"
                            + "Object.defineProperty(navigator, 'languages', { get: () => ['ru-RU','ru','en-US'] });"
                            + "Object.defineProperty(navigator, 'plugins', { get: () => [1,2,3,4,5] });"
                            + "window.chrome = { runtime: {} };");

            Page page = context.newPage();

            int sectionsOk = 0, netFailsInRow = 0;
            int rootNo = 0;
            int rootTotal = roots.size();
            for (String root : roots) {
                rootNo++;
                catalogTitle = ProfiCatalogs.title(root);
                progress.section(catalogTitle, rootNo, rootTotal);
                if (!root.contains("geo-astrahan") && !root.contains("geo-astrakhan")) {
                    warnings.add("Профи.ру: пропущен адрес без geo-astrahan: " + root);
                    continue;
                }
                report.startCatalog(catalogTitle);
                catalogDeadline = System.currentTimeMillis() + pp.getMaxMinutesPerCatalog() * 60_000L;
                st.timedOut = false;
                String stop = "каталог пройден";
                try {
                    collectFromList(page, root, out, rejected, seen, alreadyKnown, st);
                    sectionsOk++;
                    netFailsInRow = 0;
                    if (st.timedOut) stop = "остановлен по лимиту времени (" + pp.getMaxMinutesPerCatalog() + " мин), остальное — в следующий раз";
                } catch (Exception e) {
                    String why = shortError(e);
                    stop = "ошибка: " + why;
                    warnings.add("Профи.ру: «" + catalogTitle + "» не открылся — " + why);
                    log.warn("Profi scrape error на {}: {}", root, why);
                    if (isNetworkError(e)) {
                        netFailsInRow++;
                        if (netFailsInRow >= pp.getAbortAfterNetworkFailures() && sectionsOk == 0) {
                            unavailable = true;
                            warnings.add("Профи.ру недоступен: " + networkHint());
                            progress.detail("Профи.ру недоступен, остановка");
                            break;
                        }
                    } else {
                        netFailsInRow = 0;
                    }
                }
                report.endCatalog(stop);
                pause();
            }
            browser.close();
        } catch (Exception e) {
            warnings.add("Профи.ру: критическая ошибка Playwright — " + e.getMessage());
            log.error("Playwright fatal error", e);
        }

        // Статистика — в лог, а не на страницу
        log.info("Профи.ру: итог — открыто профилей {}, принято {}, отклонено {}, уже были в базе {}",
                st.opened, st.accepted, st.rejected, st.known);
        if (st.opened == 0 && st.known == 0 && out.isEmpty() && warnings.isEmpty()) {
            warnings.add("Профи.ру: не найдено ни одного профиля (подробности в логе и в папке profi-debug/).");
        }
        return new Result(out, warnings, rejected, unavailable, st.reasons);
    }

    // ===================== сеть: повторы, понятные ошибки, диагностика =====================

    /** Ошибки уровня сети Chromium: net::ERR_TIMED_OUT, ERR_CONNECTION_RESET, ERR_NAME_NOT_RESOLVED, ERR_PROXY... */
    private static boolean isNetworkError(Throwable e) {
        String m = e.getMessage();
        return m != null && m.contains("net::ERR_");
    }

    /** Короткая причина вместо огромной простыни со стеком Playwright. */
    private static String shortError(Throwable e) {
        String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        Matcher mm = Pattern.compile("net::ERR_[A-Z_]+").matcher(m);
        if (mm.find()) return mm.group();
        int i = m.indexOf("Call log");
        if (i > 0) m = m.substring(0, i);
        m = m.replaceAll("\\s+", " ").trim();
        return m.length() > 160 ? m.substring(0, 160) + "…" : m;
    }

    /** Открывает страницу; при сетевой ошибке повторяет с нарастающей паузой (3 с, 6 с…). */
    private void navigate(Page p, String url, int attempts) {
        RuntimeException last = null;
        for (int i = 1; i <= attempts; i++) {
            try {
                p.navigate(url, new Page.NavigateOptions()
                        .setWaitUntil(WaitUntilState.DOMCONTENTLOADED)
                        .setTimeout(props.getProfi().getNavigationTimeoutMs()));
                return;
            } catch (RuntimeException e) {
                last = e;
                if (!isNetworkError(e) || i == attempts) break;
                log.warn("Профи.ру: {} (попытка {} из {}), повторю через {} с", shortError(e), i, attempts, 3 * i);
                try { Thread.sleep(3000L * i); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
            }
        }
        throw last;
    }

    /**
     * Подсказка администратору. Дополнительно пробуем открыть profi.ru обычным запросом из Java:
     * если Java достучался, а Chromium нет — виноваты прокси/антивирус/настройки браузера;
     * если не достучался и Java — недоступен сам сайт с этого компьютера (сеть, VPN, блокировка IP).
     */
    private String networkHint() {
        String java;
        try {
            long t0 = System.currentTimeMillis();
            HttpResponse<Void> r = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                    .followRedirects(HttpClient.Redirect.NORMAL).build()
                    .send(HttpRequest.newBuilder(URI.create("https://profi.ru/")).timeout(Duration.ofSeconds(8))
                                    .header("User-Agent", props.getProfi().getUserAgent()).GET().build(),
                            HttpResponse.BodyHandlers.discarding());
            java = "из Java сайт отвечает (HTTP " + r.statusCode() + " за " + (System.currentTimeMillis() - t0)
                    + " мс), значит проблема в браузере: проверьте прокси/VPN/антивирус, попробуйте "
                    + "parser.profi.browser-channel=chrome или parser.profi.headless=false";
        } catch (Exception e) {
            java = "из Java сайт тоже не открывается (" + e.getClass().getSimpleName() + "): проверьте, открывается ли "
                    + "profi.ru в обычном браузере на этом компьютере; возможна блокировка IP после частых запусков "
                    + "(подождите несколько часов, смените сеть/включите VPN или задайте parser.profi.proxy)";
        }
        return java;
    }

    private static class Stats {
        int opened, accepted, rejected, known;
        boolean timedOut;
        final ImportProgress progress;
        final ParserReport report;
        final java.util.function.Consumer<Candidate> onCandidate;
        final java.util.function.BiConsumer<String, String> onRejected;
        final java.util.Map<String, String> reasons = new java.util.LinkedHashMap<>();   // id -> почему отклонён
        Stats(ImportProgress progress, ParserReport report, java.util.function.Consumer<Candidate> onCandidate,
              java.util.function.BiConsumer<String, String> onRejected) {
            this.progress = progress; this.report = report; this.onCandidate = onCandidate; this.onRejected = onRejected;
        }
    }

    /** Человеческое название каталога, который сейчас обходится («Каталог психологов»). */
    private String catalogTitle = "";
    /** Когда нужно остановить текущий каталог (предохранитель от слишком долгой работы). */
    private long catalogDeadline = Long.MAX_VALUE;

    // ===================== список специалистов =====================

    private void collectFromList(Page page, String root, List<Candidate> out, List<String> rejected,
                                 Set<String> seen, Predicate<String> alreadyKnown, Stats st) {
        String section = sectionOf(root);
        String tag = section.replaceAll("[^a-zA-Z0-9]+", "_");
        int[] rootOpened = {0};   // лимит профилей считается отдельно для каждого раздела
        int o0 = st.opened, a0 = st.accepted, r0 = st.rejected, k0 = st.known;

        int found = processListPage(page, withProfilesTab(root), "list_" + tag, section,
                out, rejected, seen, alreadyKnown, st, true, rootOpened);

        if (found == 0 && !st.timedOut) {
            log.info("Профи.ру [{}]: на странице-списке профилей нет — пробую обычную страницу раздела", section);
            found = processListPage(page, root.replaceAll("[?#].*$", ""), "landing_" + tag, section,
                    out, rejected, seen, alreadyKnown, st, false, rootOpened);
        }

        if (found == 0 && !st.timedOut) {
            // Это, скорее всего, страница-категория (например, «Спорт» или «Юристы») с подразделами.
            // Берём ссылки на подразделы и пробуем открыть списки специалистов в них. Правила — родительского раздела.
            List<String> children = discoverChildSections(page, root);
            log.info("Профи.ру [{}]: найдено подразделов: {} {}", section, children.size(), children);
            for (String child : children) {
                String childTag = tag + "_" + sectionOf(child).replaceAll("[^a-zA-Z0-9]+", "_");
                processListPage(page, withProfilesTab(child), "list_" + childTag, section,
                        out, rejected, seen, alreadyKnown, st, true, rootOpened);
                if (rootOpened[0] >= props.getMaxProfilesPerRun() || st.timedOut) break;
                pause();
            }
        }

        log.info("Профи.ру [{}]: итог раздела — открыто {}, принято {}, отклонено {}, уже были в базе {}",
                section, st.opened - o0, st.accepted - a0, st.rejected - r0, st.known - k0);
    }

    /** Ссылки на подразделы текущей страницы: …/sport/<подраздел>/ (только прямые потомки, не больше 10). */
    private List<String> discoverChildSections(Page page, String root) {
        String path = root.replaceAll("^https?://[^/]+", "").replaceAll("[?#].*$", "");
        if (!path.endsWith("/")) path += "/";
        Set<String> out = new LinkedHashSet<>();
        try {
            Object res = page.evaluate("() => Array.from(document.querySelectorAll('a[href]')).map(a => a.getAttribute('href'))");
            if (res instanceof List<?> list) {
                for (Object o : list) {
                    if (o == null) continue;
                    String h = o.toString().replaceAll("[?#].*$", "").replaceFirst("^https?://profi\\.ru", "");
                    if (h.startsWith(path) && h.length() > path.length()) {
                        String rest = h.substring(path.length()).replaceAll("/+$", "");
                        if (!rest.isEmpty() && !rest.contains("/")) out.add("https://profi.ru" + path + rest + "/");
                    }
                    if (out.size() >= 10) break;
                }
            }
        } catch (Exception e) {
            log.debug("Профи.ру: не удалось собрать подразделы: {}", e.getMessage());
        }
        return new ArrayList<>(out);
    }

    private int processListPage(Page page, String url, String tag, String section, List<Candidate> out,
                                List<String> rejected, Set<String> seen, Predicate<String> alreadyKnown,
                                Stats st, boolean paginate, int[] rootOpened) {
        log.info("Профи.ру: открываю {}", url);
        st.progress.detail(catalogTitle + ": открываю список специалистов");
        navigate(page, url, props.getProfi().getNavigationRetries());
        dismissCookieBanner(page);
        // Ждём, пока список ДЕЙСТВИТЕЛЬНО отрисуется (раньше снимок мог сделаться по пустому каркасу страницы)
        boolean listed = waitForListing(page, paginate ? 20_000 : 5_000);
        if (!listed) log.info("Профи.ру [{}]: список специалистов не появился за отведённое время", section);

        int totalFound = 0;
        for (int round = 1; round <= (paginate ? MAX_LIST_ROUNDS : 1); round++) {
            autoScroll(page);
            List<String> urls = collectProfileUrls(page);
            totalFound = Math.max(totalFound, urls.size());

            if (round == 1 && urls.isEmpty()) {
                diagnose(page, tag);      // снимок и HTML — в profi-debug/, сообщение — только в лог
                return 0;
            }

            int fresh = 0;
            for (String u : urls) {
                if (System.currentTimeMillis() > catalogDeadline) {
                    st.timedOut = true;
                    log.info("Профи.ру [{}]: лимит времени на каталог ({} мин) — останавливаюсь, найденное сохранено",
                            section, props.getProfi().getMaxMinutesPerCatalog());
                    return totalFound;
                }
                String externalId = stableId(u);
                if (!seen.add(externalId)) continue;     // уже видели в этом запуске
                fresh++;
                if (alreadyKnown.test(externalId)) { st.known++; st.report.known(); st.progress.knownSkipped(); continue; }   // есть в базе — не открываем
                if (rootOpened[0] >= props.getMaxProfilesPerRun()) {
                    log.info("Профи.ру [{}]: достигнут лимит {} НОВЫХ профилей на раздел — остальные в следующий запуск",
                            section, props.getMaxProfilesPerRun());
                    return totalFound;
                }
                rootOpened[0]++;
                st.opened++;

                long t0 = System.nanoTime();
                Inspection ins = inspectProfile(page, u, section);
                long openMs = (System.nanoTime() - t0) / 1_000_000;
                if (ins.candidate() != null) {
                    out.add(ins.candidate());
                    st.accepted++;
                    st.report.profile(externalId, openMs, true, "принят");
                    // сразу отдаём кандидата на оценку и сохранение: при аварии найденное не пропадёт
                    try { st.onCandidate.accept(ins.candidate()); }
                    catch (Exception e) { log.warn("Профи.ру: не удалось обработать кандидата {}: {}", externalId, e.getMessage()); }
                } else {
                    st.rejected++;
                    String why = ins.reason() == null ? "не загрузился" : ins.reason();
                    st.report.profile(externalId, openMs, false,
                            ins.definiteReject() ? "отклонён: " + why : "страница не загрузилась (повтор в следующий раз)");
                    if (ins.definiteReject()) {
                        rejected.add(externalId);
                        if (ins.reason() != null) st.reasons.put(externalId, ins.reason());
                        try { st.onRejected.accept(externalId, why); }
                        catch (Exception e) { log.warn("Профи.ру: не удалось сохранить отказ {}: {}", externalId, e.getMessage()); }
                    }
                }
                st.progress.profileChecked(ins.candidate() != null);
                pause();
            }
            log.info("Профи.ру [{}]: раунд {} — профилей на странице {}, новых для проверки {}",
                    section, round, urls.size(), fresh);

            // Листаем дальше, пока кнопка «Показать ещё» есть: уже известные профили пролистываются без открытия,
            // поэтому новые специалисты, стоящие ниже в списке, тоже находятся.
            if (!paginate) break;
            if (System.currentTimeMillis() > catalogDeadline) {
                st.timedOut = true;
                log.info("Профи.ру [{}]: лимит времени на каталог — прекращаю листать список", section);
                break;
            }
            st.progress.detail(catalogTitle + ": загружаю следующую порцию списка (раунд " + round + ")");
            if (!clickShowMore(page)) {
                log.info("Профи.ру [{}]: список закончился (кнопки «Показать ещё» больше нет)", section);
                break;
            }
        }
        return totalFound;
    }

    /** Снимок и HTML страницы для отладки. Пишет в profi-debug/ и в лог (на страницу импорта не выводится). */
    private void diagnose(Page page, String tag) {
        try {
            String body = ParserCriteria.norm(page.innerText("body"));
            boolean botWall = body.contains("captcha") || body.contains("капча") || body.contains("не робот")
                    || body.contains("подозрительн") || body.contains("доступ ограничен")
                    || body.contains("access denied") || body.contains("qrator");
            log.warn("Профи.ру [диагностика {}]: URL={}; заголовок «{}»; признаки защиты от ботов: {}",
                    tag, page.url(), page.title(), botWall ? "ДА" : "нет");
            Path dir = Paths.get("profi-debug");
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(tag + ".html"), page.content());
            page.screenshot(new Page.ScreenshotOptions().setPath(dir.resolve(tag + ".png")).setFullPage(true));
        } catch (Exception e) {
            log.warn("Профи.ру: диагностика не удалась: {}", e.getMessage());
        }
    }

    private static String withProfilesTab(String url) {
        if (url.contains("tabName=")) return url;
        return url + (url.contains("?") ? "&" : "?") + "seamless=1&tabName=PROFILES";
    }

    /** Ссылки на профили: id берутся из всего HTML страницы (profileId=…, chosenProfileId=…, /profile/…). */
    private List<String> collectProfileUrls(Page page) {
        Set<String> ids = extractIds(page.content());
        List<String> urls = new ArrayList<>();
        for (String id : ids) urls.add("https://profi.ru/profile/" + id + "/");
        return urls;
    }

    private static Set<String> extractIds(String html) {
        Set<String> ids = new LinkedHashSet<>();
        if (html == null) return ids;
        for (Pattern p : new Pattern[]{PROFILE_ID, CHOSEN_ID}) {
            Matcher m = p.matcher(html);
            while (m.find()) ids.add(m.group(1));
        }
        return ids;
    }

    // ===================== профиль =====================

    private Inspection inspectProfile(Page listPage, String url, String section) {
        Page p = null;
        try {
            p = listPage.context().newPage();
            navigate(p, url, 2);
            p.waitForTimeout(1500);

            String body = p.innerText("body");
            if (body == null || body.length() < 200) {
                log.info("Профи.ру: страница не загрузилась (временно) — {}", url);
                return new Inspection(null, false);          // не запоминаем: попробуем в следующий раз
            }

            // 0) «Была в сети больше года назад» — специалист неактивен, такого кандидата не берём
            if (ParserCriteria.isLongInactive(body.length() > 1500 ? body.substring(0, 1500) : body)) {
                log.info("Профи.ру: ОТКЛОНЁН (неактивен: была в сети больше года назад) — {}", url);
                return new Inspection(null, true, "неактивен: была в сети больше года назад");
            }

            // 1) настоящий профиль? Должно быть содержимое (описание / квалификация / услуги).
            //    «Скрытые» объявления показывают только «Быстрый поиск специалистов» — содержимого нет.
            java.util.Map<String, String> secs = parseSections(body);
            String about = collapse(secs.getOrDefault("О себе", section(body, "О себе", "Образование")));
            String edu = collapse(secs.getOrDefault("Образование", ""));
            String exp = collapse(secs.getOrDefault("Опыт", ""));
            String ach = collapse(secs.getOrDefault("Достижения", ""));
            String servicesRaw = secs.getOrDefault("Услуги и цены", "");
            String services = serviceNames(servicesRaw, 5);

            String qualLine = lineStartingWith(body, "Специалист подтвердил квалификацию");
            String qual = qualLine.replaceFirst("(?iu)^специалист подтвердил квалификацию по\\s*", "").trim();
            String audience = lineAfter(body, qualLine, "Может");
            String rating = extractRating(body);

            if (about.length() < 20 && qual.isBlank() && services.isBlank()) {
                log.info("Профи.ру: ОТКЛОНЁН (скрытое объявление / нет описания) — {}", url);
                return new Inspection(null, true, "скрытый профиль / нет описания");
            }

            // 2) регион
            String region = detectRegion(p, body, url);
            if (region == null) {
                log.info("Профи.ру: ОТКЛОНЁН (не Астрахань / дистанционно) — {}", url);
                return new Inspection(null, true, "регион не подтверждён");
            }

            // 3) текст карточки: ВСЕ разделы профиля (для поиска ОВЗ в описании, образовании, опыте, достижениях)
            StringBuilder sb = new StringBuilder();
            if (!qual.isBlank()) sb.append("Квалификация: ").append(qual).append('\n');
            if (!audience.isBlank()) sb.append(audience).append('\n');
            if (!rating.isBlank()) sb.append("Рейтинг: ").append(rating).append('\n');
            if (!about.isBlank()) sb.append("О себе: ").append(cut(about, 2500)).append('\n');
            if (!edu.isBlank()) sb.append("Образование: ").append(cut(edu, 1200)).append('\n');
            if (!exp.isBlank()) sb.append("Опыт: ").append(cut(exp, 800)).append('\n');
            if (!ach.isBlank()) sb.append("Достижения: ").append(cut(ach, 800)).append('\n');
            if (!services.isBlank()) sb.append("Услуги: ").append(services);
            String text = cut(sb.toString().trim(), 6500);

            String fullName = extractName(p, body);
            String name = fullName != null ? shortName(fullName) : fallbackName(p);

            String title = sectionLabel(section);        // запасное название; ИИ заменит его на более точное

            log.info("Профи.ру: ПРИНЯТ '{}' ({}) — регион: {}", name, url, region);
            return new Inspection(new Candidate("PROFI", stableId(url), title, name, region, text,
                    stripQuery(url), section), false);
        } catch (Exception e) {
            log.warn("Профи.ру: не удалось разобрать профиль {}: {}", url, e.getMessage());
            return new Inspection(null, false);
        } finally {
            if (p != null) { try { p.close(); } catch (Exception ignored) { } }
        }
    }

    private static final List<String> HEADINGS = List.of(
            "О себе", "Образование", "Опыт", "Достижения", "Услуги и цены",
            "Портфолио", "Фото", "Видео", "Отзывы", "Похожие специалисты", "Похожие");

    /** Делит текст профиля на разделы по заголовкам, стоящим на отдельной строке. Отзывы и «похожие» отбрасываются. */
    private static java.util.Map<String, String> parseSections(String body) {
        java.util.Map<String, String> res = new java.util.LinkedHashMap<>();
        String current = null;
        StringBuilder sb = new StringBuilder();
        for (String line : body.split("\\R")) {
            String t = line.trim();
            if (HEADINGS.contains(t)) {
                if (current != null && !res.containsKey(current)) res.put(current, sb.toString().trim());
                sb.setLength(0);
                if (t.equals("Отзывы") || t.startsWith("Похожие")) { current = null; break; }
                current = res.containsKey(t) ? null : t;
                continue;
            }
            if (current != null) sb.append(line).append('\n');
        }
        if (current != null && !res.containsKey(current)) res.put(current, sb.toString().trim());
        return res;
    }

    /** Имя для профилей, где оно не в формате «Имя Ф.» (компании, ИП): заголовок страницы, если он осмысленный. */
    private String fallbackName(Page p) {
        try {
            Locator h1 = p.locator("h1");
            if (h1.count() > 0) {
                String t = h1.first().innerText().trim();
                String n = ParserCriteria.norm(t);
                if (!t.isEmpty() && t.length() <= 60 && !n.contains("быстрый поиск") && !n.contains("профи")) return t;
            }
        } catch (Exception ignored) { }
        return "Специалист";
    }

    /** Имя специалиста: из h1 или из первых строк страницы. null — это не профиль (скрытое объявление). */
    private String extractName(Page p, String body) {
        try {
            Locator h1 = p.locator("h1");
            if (h1.count() > 0) {
                String t = h1.first().innerText().trim();
                if (NAME.matcher(t).matches()) return t;
            }
        } catch (Exception ignored) { }
        int seen = 0;
        for (String l : body.split("\\R")) {
            String t = l.trim();
            if (t.isEmpty()) continue;
            if (NAME.matcher(t).matches()) return t;
            if (++seen > 15) break;
        }
        return null;
    }

    /** «Екатерина Петровна Преображенская» -> «Екатерина П.»; «Анатолий П.» остаётся как есть. */
    static String shortName(String full) {
        String[] t = full.trim().split("\\s+");
        if (t.length == 1) return full.trim();
        if (t[1].endsWith(".")) return t[0] + " " + t[1];
        return t[0] + " " + t[t.length - 1].charAt(0) + ".";
    }

    /** Строгое определение региона. Возвращает подпись региона или null (=отклонить). */
    /**
     * Регион профиля. Принимаем ТОЛЬКО при положительном подтверждении, что адрес — Астрахань или Астраханская
     * область; всё неопределённое отклоняется. Порядок проверок (адрес важнее всего остального):
     *
     *  1. Строки адреса в шапке профиля (между «Связаться» и «О себе»). Если хоть одна строка называет ДРУГОЙ
     *     регион (Москва, Волгоград, «…обл.») — сразу отказ.
     *  2. Заголовок/описание страницы: если там явно другой город — отказ (дополнительная страховка).
     *  3. В шапке названа Астрахань/город/район области — принято (метка = эта строка).
     *  4. Адреса-города нет, но есть очный приём/выезд: открываем «Показать на карте» и читаем ТОЛЬКО окно карты:
     *     текст адреса и координаты. Астрахань на карте — принято; другой регион — отказ.
     *     Если карта ничего не дала, а в шапке была строка «только район» («Кировский») — принимаем по району.
     *  5. Иначе (только дистанционно, адреса нет, «Ленинский проспект» без города) — отказ.
     *
     *  Название района само по себе (в т.ч. «Ленинский проспект») регион не доказывает: см. ParserCriteria.
     *  Образование («окончил Астраханский университет») больше НЕ считается признаком региона.
     */
    private String detectRegion(Page profile, String body, String url) {
        String header = headerBlock(body);
        String headerN = ParserCriteria.norm(header);
        boolean onSite = ON_SITE_MARKERS.stream().anyMatch(headerN::contains);

        String astrLine = null, districtLine = null;
        for (String raw : header.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty() || line.length() > 60) continue;
            // чужим регионом считаем только явное название места (Москва, Волгоград…), а не общие слова
            if (ParserCriteria.hasForeignPlace(line)) {
                log.info("Профи.ру: регион — в шапке указан другой город: «{}»", line);
                return null;
            }
            if (astrLine == null && ParserCriteria.mentionsAstrakhan(line)) astrLine = line;
            else if (districtLine == null && ParserCriteria.districtOnly(line)) districtLine = line;
        }

        if (astrLine != null) return regionLabel(astrLine);

        if (!onSite) {
            log.info("Профи.ру: регион не подтверждён — нет адреса в Астрахани (дистанционно или адрес не указан)");
            dumpRegionSample(url, header, body);
            return null;
        }

        MapInfo map = readMapInfo(profile);
        switch (map.verdict()) {
            case FOREIGN:
                log.info("Профи.ру: регион — по карте другой регион: «{}»", cut(map.note(), 150));
                return null;
            case ASTRAKHAN:
                return districtLine != null ? regionLabel(districtLine) : map.label();
            default:
                if (districtLine != null) {
                    log.info("Профи.ру: карта не подтвердила адрес, принимаю по названию района: «{}»", districtLine);
                    return regionLabel(districtLine);
                }
                log.info("Профи.ру: регион не подтверждён — адрес без города, карта ничего не показала");
                dumpRegionSample(url, header, body);
                return null;
        }
    }

    private int regionDumps = 0;

    /**
     * Если регион не подтвердился, сохраняет шапку профиля в profi-debug/ (первые 3 случая за запуск):
     * по этим файлам видно, как на самом деле выглядит адрес, и можно подправить фильтр.
     */
    private void dumpRegionSample(String url, String header, String body) {
        if (regionDumps >= 3) return;
        regionDumps++;
        try {
            java.nio.file.Path dir = java.nio.file.Paths.get("profi-debug");
            java.nio.file.Files.createDirectories(dir);
            String text = url + "\n\n=== ШАПКА (от «Связаться» до «О себе») ===\n" + header
                    + "\n\n=== НАЧАЛО СТРАНИЦЫ ===\n" + (body.length() > 1500 ? body.substring(0, 1500) : body);
            java.nio.file.Files.writeString(dir.resolve("region-sample-" + regionDumps + ".txt"), text);
        } catch (Exception ignored) { }
    }

    /** Метка региона для карточки; обязательно проходит ParserCriteria.classifyRegion == ASTRAKHAN. */
    private static String regionLabel(String line) {
        if (ParserCriteria.isAstrakhanAddress(line)) return line;
        return (ParserCriteria.isCityDistrict(line) ? "Астрахань, " : "Астраханская область, ") + line;
    }

    /** Блок от «Связаться»/«Написать сообщение» до «О себе». */
    private static String headerBlock(String body) {
        int a1 = body.indexOf("Связаться");
        int a2 = body.indexOf("Написать сообщение");
        int a = a1 < 0 ? a2 : (a2 < 0 ? a1 : Math.min(a1, a2));
        if (a < 0) a = 0;
        int b = body.indexOf("О себе", a);
        if (b < 0) b = Math.min(body.length(), a + 700);
        return body.substring(a, b);
    }

    private record MapInfo(ParserCriteria.RegionVerdict verdict, String label, String note) {
        static MapInfo unknown() { return new MapInfo(ParserCriteria.RegionVerdict.UNKNOWN, null, ""); }
    }

    /** Признак того, что рядом с числами стоят именно координаты карты (ll=, pt=, center, lat, lon, @…). */
    private static final Pattern COORD_CONTEXT = Pattern.compile("(?i)(?:\\bll|\\bpt|center|coords?|geo|lat|lng|lon|@)[^0-9]{0,12}$");

    /**
     * Нажимает «Показать на карте» и читает ТОЛЬКО всплывающее окно карты (не всю страницу):
     * раньше брались любые блоки с «map» в классе и все числа страницы, из-за чего чужие адреса проходили.
     */
    private MapInfo readMapInfo(Page p) {
        try {
            Locator btn = p.locator("text=Показать на карте");
            if (btn.count() == 0) return MapInfo.unknown();
            btn.first().scrollIntoViewIfNeeded();
            btn.first().click();
            p.waitForTimeout(2000);

            Locator dialogs = p.locator("[role='dialog'], [aria-modal='true'], [class*='odal']");
            StringBuilder text = new StringBuilder();
            for (String t : dialogs.allInnerTexts()) {
                if (t != null && t.length() <= 1500) text.append(t).append(' ');   // слишком длинное — это обёртка всей страницы
            }
            StringBuilder html = new StringBuilder();
            Object res = dialogs.evaluateAll("els => els.map(e => e.outerHTML.length > 60000 ? '' : e.outerHTML)");
            if (res instanceof List<?> list) for (Object o : list) if (o != null) html.append(o).append(' ');
            try { p.keyboard().press("Escape"); } catch (Exception ignored) { }

            String t = text.toString().trim();
            log.info("Профи.ру: данные с карты: {}", cut(t, 200));

            ParserCriteria.RegionVerdict tv = ParserCriteria.classifyRegion(t);
            if (tv == ParserCriteria.RegionVerdict.FOREIGN) {
                return new MapInfo(tv, null, t);
            }
            if (tv == ParserCriteria.RegionVerdict.ASTRAKHAN) {
                return new MapInfo(tv, "Астрахань (по карте)", t);
            }
            // Текста нет — пробуем координаты (только внутри окна карты и только рядом с признаком «координаты»)
            String h = html.toString();
            Matcher m = COORD.matcher(h);
            int guard = 0;
            while (m.find() && guard++ < 300) {
                String before = h.substring(Math.max(0, m.start() - 16), m.start());
                if (!COORD_CONTEXT.matcher(before).find()) continue;
                double x = Double.parseDouble(m.group(1)), y = Double.parseDouble(m.group(2));
                if (inBox(x, y) || inBox(y, x)) {
                    return new MapInfo(ParserCriteria.RegionVerdict.ASTRAKHAN,
                            "Астраханская область (по координатам карты)", t);
                }
            }
            return MapInfo.unknown();
        } catch (Exception e) {
            log.debug("Профи.ру: не удалось прочитать карту: {}", e.getMessage());
            return MapInfo.unknown();
        }
    }

    private static boolean inBox(double lat, double lon) {
        return lat >= LAT_MIN && lat <= LAT_MAX && lon >= LON_MIN && lon <= LON_MAX;
    }

    // ===================== разбор текста профиля =====================

    private static String collapse(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim();
    }

    private static String lineStartingWith(String body, String prefix) {
        for (String l : body.split("\\R")) {
            String t = l.trim();
            if (t.regionMatches(true, 0, prefix, 0, prefix.length())) return t;
        }
        return "";
    }

    private static String lineAfter(String body, String after, String prefix) {
        if (after == null || after.isBlank()) return "";
        String[] lines = body.split("\\R");
        for (int i = 0; i < lines.length - 1; i++) {
            if (lines[i].trim().equals(after)) {
                String next = lines[i + 1].trim();
                return next.startsWith(prefix) ? next : "";
            }
        }
        return "";
    }

    private static String extractRating(String body) {
        String rating = "", reviews = "";
        for (String l : body.split("\\R")) {
            String t = l.trim();
            if (rating.isEmpty() && t.matches("\\d[,.]\\d{1,2}")) rating = t;
            else if (reviews.isEmpty() && t.matches("(?iu)\\d+\\s+отзыв\\p{L}*")) reviews = t;
            if (!rating.isEmpty() && !reviews.isEmpty()) break;
        }
        if (rating.isEmpty() && reviews.isEmpty()) return "";
        return rating.isEmpty() ? reviews : (reviews.isEmpty() ? rating : rating + " · " + reviews);
    }

    /** Название раздела по адресу — запасное название карточки (ИИ заменит на более точное). */
    private static String sectionLabel(String section) {
        return switch (section.toLowerCase()) {
            case "psihologia", "psiholog", "psihologi-dlya-vzroslyh" -> "Психолог";
            case "detskaya-psihologiya" -> "Детский психолог";
            case "neyropsihologiya" -> "Нейропсихолог";
            case "logoped" -> "Логопед";
            case "defektologia" -> "Дефектолог";
            case "preschool" -> "Дошкольный педагог";
            case "pedagogika" -> "Педагог";
            case "jurist" -> "Юрист";
            case "sport" -> "Тренер";
            case "sidelka" -> "Сиделка";
            default -> {
                String s = section.replace('-', ' ').replace('_', ' ');
                yield s.isEmpty() ? "Специалист" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
            }
        };
    }

    private static String section(String body, String start, String end) {
        int a = body.indexOf(start);
        if (a < 0) return "";
        a += start.length();
        int b = end == null ? -1 : body.indexOf(end, a);
        return (b < 0 ? body.substring(a) : body.substring(a, b)).trim();
    }

    /** Текст от заголовка start до ближайшего из заголовков ends (отзывы и «похожие» в услуги не попадают). */
    private static String sectionUntilAny(String body, String start, String... ends) {
        int a = body.indexOf(start);
        if (a < 0) return "";
        a += start.length();
        int b = -1;
        for (String e : ends) {
            int i = body.indexOf(e, a);
            if (i >= 0 && (b < 0 || i < b)) b = i;
        }
        return (b < 0 ? body.substring(a) : body.substring(a, b)).trim();
    }

    private static String serviceNames(String raw, int max) {
        List<String> names = new ArrayList<>();
        for (String l : raw.split("\\R")) {
            String s = l.trim();
            if (s.isEmpty() || s.contains("₽") || s.toLowerCase().startsWith("длительность")) continue;
            if (!names.contains(s)) names.add(s);
            if (names.size() >= max) break;
        }
        return String.join(", ", names);
    }

    // ===================== вспомогательные =====================

    /** Последний сегмент адреса раздела: …/repetitor/logoped/ -> "logoped". */
    private static String sectionOf(String root) {
        String path = root.replaceAll("[?#].*$", "").replaceAll("/+$", "");
        int i = path.lastIndexOf('/');
        return i < 0 ? path : path.substring(i + 1);
    }

    /** Ждём появления карточек специалистов (у каждой есть кнопка «Написать сообщение») или кнопки «Показать ещё». */
    private boolean waitForListing(Page page, double timeoutMs) {
        try {
            page.waitForSelector("[data-testid='profile_action_button'], [data-testid='listing_show_more_button']",
                    new Page.WaitForSelectorOptions().setTimeout(timeoutMs));
            page.waitForTimeout(800);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Закрывает плашку cookies («Хорошо»), чтобы она не перекрывала кнопки. */
    private void dismissCookieBanner(Page page) {
        try {
            Locator ok = page.locator("button:has-text('Хорошо')");
            if (ok.count() > 0 && ok.first().isVisible()) ok.first().click();
        } catch (Exception ignored) { }
    }

    /** Сколько карточек специалистов сейчас на странице. */
    private int countCards(Page page) {
        try {
            Object n = page.evaluate("() => document.querySelectorAll(\"[data-testid='profile_action_button']\").length");
            int c = (n instanceof Number num) ? num.intValue() : 0;
            return c > 0 ? c : extractIds(page.content()).size();
        } catch (Exception e) {
            return 0;
        }
    }

    /** Листаем страницу вниз до конца, чтобы подгрузились все ленивые блоки. */
    private void autoScroll(Page page) {
        try {
            long prevHeight = -1;
            for (int i = 0; i < 30; i++) {
                page.evaluate("() => window.scrollBy(0, window.innerHeight * 0.9)");
                page.waitForTimeout(250);
                Object h = page.evaluate("() => document.body.scrollHeight");
                long cur = (h instanceof Number n) ? n.longValue() : 0;
                if (cur == prevHeight) break;
                prevHeight = cur;
            }
            page.evaluate("() => window.scrollTo(0, document.body.scrollHeight)");
            page.waitForTimeout(400);
        } catch (Exception ignored) { }
    }

    /**
     * Нажимает «Показать ещё N» и ждёт, пока на странице станет больше карточек.
     * Кнопка на Профи: <button data-testid="listing_show_more_button" data-shmid="pagination_next">.
     * Прогресс считаем по числу КАРТОЧЕК (раньше считали ссылки /profile/, которых в списке нет —
     * из-за этого парсер думал, что список не вырос, и переставал листать).
     */
    private boolean clickShowMore(Page page) {
        try {
            int before = countCards(page);
            boolean clicked = false;

            Locator btn = page.locator("button[data-testid='listing_show_more_button'], button[data-shmid='pagination_next']");
            if (btn.count() > 0) {
                try {
                    btn.first().scrollIntoViewIfNeeded();
                    page.waitForTimeout(300);
                    btn.first().click();
                    clicked = true;
                } catch (Exception e) {
                    log.debug("Профи.ру: обычный клик по «Показать ещё» не удался: {}", e.getMessage());
                }
            }
            if (!clicked) {   // запасной вариант: ищем кнопку по тексту (учитывает неразрывные пробелы и «ещё/еще»)
                Object r = page.evaluate("() => { const b = Array.from(document.querySelectorAll('button'))"
                        + ".find(x => /Показать\\s*[её]щ[её]/.test(x.textContent)); "
                        + "if (!b) return false; b.scrollIntoView({block:'center'}); b.click(); return true; }");
                clicked = Boolean.TRUE.equals(r);
            }
            if (!clicked) return false;

            for (int i = 0; i < 24; i++) {            // ждём до ~12 секунд
                page.waitForTimeout(500);
                if (countCards(page) > before) {
                    log.info("Профи.ру: «Показать ещё» — карточек было {}, стало {}", before, countCards(page));
                    return true;
                }
            }
            log.info("Профи.ру: после «Показать ещё» новых карточек не появилось (карточек {})", before);
            return false;
        } catch (Exception e) {
            log.warn("Профи.ру: «Показать ещё» не удалось: {}", e.getMessage());
            return false;
        }
    }

    private static String stripQuery(String url) {
        return url.replaceAll("[?#].*$", "");
    }

    private static String stableId(String url) {
        try {
            URI u = URI.create(url);
            return (u.getPath() == null ? url : u.getPath()).replaceAll("/+$", "");
        } catch (IllegalArgumentException e) {
            return url;
        }
    }

    private void pause() {
        try { Thread.sleep(props.getRequestDelayMs()); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static String cut(String s, int n) {
        return s == null ? null : (s.length() <= n ? s : s.substring(0, n));
    }
}