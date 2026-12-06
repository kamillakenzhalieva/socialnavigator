package com.social_navigator_ar.admin.parser;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Отчёт РАЗРАБОТЧИКА о работе парсера: сколько времени уходит на одну карточку и на каждый каталог.
 * На страницу администратора не выводится — пишется в папку {@code parser-reports/} (настройка
 * parser.profi.report-dir) двумя файлами на запуск:
 *   parser-report-ГГГГММДД-ЧЧммсс.txt — сводка: время по каталогам, среднее/мин/макс на профиль, самые медленные;
 *   parser-report-ГГГГММДД-ЧЧммсс.csv — таблица «каждый профиль: каталог, итог, время открытия, время оценки».
 * Файлы дописываются по ходу работы (после каждого каталога и каждые 10 профилей), поэтому при аварийном
 * завершении сервера останутся данные до последней записи.
 */
public class ParserReport {

    private static final Logger log = LoggerFactory.getLogger(ParserReport.class);
    private static final DateTimeFormatter FILE_TS = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter HUMAN_TS = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    private static final class CatalogStat {
        String title;
        long startNs, endNs;
        int opened, accepted, rejected, known;
        String stop = "в процессе";
    }

    private record ProfileRow(String catalog, String id, String outcome, long openMs) { }

    private static final class EvalRow {
        final String id; final long totalMs; final long aiMs; final String outcome;
        EvalRow(String id, long totalMs, long aiMs, String outcome) { this.id = id; this.totalMs = totalMs; this.aiMs = aiMs; this.outcome = outcome; }
    }

    private final String trigger;
    private final String catalogsDescription;
    private final LocalDateTime startedAt = LocalDateTime.now();
    private final long startNs = System.nanoTime();
    private final Path dir;
    private final String baseName;

    private final List<CatalogStat> catalogs = new ArrayList<>();
    private final List<ProfileRow> rows = new ArrayList<>();
    private final List<EvalRow> evals = new ArrayList<>();
    private CatalogStat current;
    private String status = "в процессе";
    private int sinceFlush = 0;

    public ParserReport(String trigger, String catalogsDescription, String reportDir) {
        this.trigger = trigger;
        this.catalogsDescription = catalogsDescription;
        this.dir = Paths.get(reportDir);
        this.baseName = "parser-report-" + startedAt.format(FILE_TS);
    }

    public synchronized void startCatalog(String title) {
        current = new CatalogStat();
        current.title = title;
        current.startNs = System.nanoTime();
        catalogs.add(current);
    }

    public synchronized void known() {
        if (current != null) current.known++;
    }

    /** Один открытый профиль: сколько миллисекунд ушло на загрузку и проверку страницы. */
    public synchronized void profile(String id, long openMs, boolean accepted, String outcome) {
        if (current == null) return;
        current.opened++;
        if (accepted) current.accepted++; else current.rejected++;
        rows.add(new ProfileRow(current.title, id, outcome, openMs));
        if (++sinceFlush >= 10) flush();
    }

    /** Оценка кандидата правилами и ИИ: общее время и время запроса к ИИ. */
    public synchronized void eval(String id, long totalMs, long aiMs, String outcome) {
        evals.add(new EvalRow(id, totalMs, aiMs, outcome));
    }

    public synchronized void endCatalog(String stopReason) {
        if (current == null) return;
        current.endNs = System.nanoTime();
        current.stop = stopReason;
        current = null;
        flush();
    }

    public synchronized void finish(String status) {
        if (current != null) endCatalog("прервано");
        this.status = status;
        flush();
    }

    // ---------- запись файлов ----------

    public synchronized void flush() {
        sinceFlush = 0;
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(baseName + ".txt"), buildText());
            Files.writeString(dir.resolve(baseName + ".csv"), buildCsv());
        } catch (Exception e) {
            log.warn("Отчёт парсера не записан: {}", e.getMessage());
        }
    }

    private static String sec(long ms) {
        return String.format(Locale.ROOT, "%.1f с", ms / 1000.0);
    }

    private static String human(long ms) {
        long s = ms / 1000;
        long h = s / 3600, m = (s % 3600) / 60, ss = s % 60;
        if (h > 0) return h + " ч " + m + " мин " + ss + " с";
        if (m > 0) return m + " мин " + ss + " с";
        return ss + " с";
    }

    private String buildText() {
        long totalMs = (System.nanoTime() - startNs) / 1_000_000;
        StringBuilder sb = new StringBuilder();
        sb.append("ОТЧЁТ ПАРСЕРА (для разработчика)\n");
        sb.append("Запуск: ").append(trigger).append(" · каталоги: ").append(catalogsDescription).append('\n');
        sb.append("Начат: ").append(startedAt.format(HUMAN_TS)).append(" · статус: ").append(status)
                .append(" · прошло: ").append(human(totalMs)).append("\n\n");

        sb.append("== По каталогам ==\n");
        for (CatalogStat c : catalogs) {
            long ms = ((c.endNs == 0 ? System.nanoTime() : c.endNs) - c.startNs) / 1_000_000;
            List<Long> times = new ArrayList<>();
            for (ProfileRow r : rows) if (r.catalog().equals(c.title)) times.add(r.openMs());
            sb.append(c.title).append(": ").append(human(ms)).append(" · итог: ").append(c.stop).append('\n');
            sb.append("  профилей открыто ").append(c.opened).append(" (принято ").append(c.accepted)
                    .append(", отклонено ").append(c.rejected).append("), пропущено известных ").append(c.known).append('\n');
            if (!times.isEmpty()) {
                long sum = 0, min = Long.MAX_VALUE, max = 0;
                for (long t : times) { sum += t; min = Math.min(min, t); max = Math.max(max, t); }
                sb.append("  время на один профиль: среднее ").append(sec(sum / times.size()))
                        .append(", минимум ").append(sec(min)).append(", максимум ").append(sec(max)).append('\n');
                if (c.opened > 0) sb.append("  на листание списка и прочее (без профилей): ")
                        .append(human(Math.max(0, ms - sum))).append('\n');
            }
            sb.append('\n');
        }

        sb.append("== Оценка кандидатов (правила + ИИ) ==\n");
        if (evals.isEmpty()) {
            sb.append("кандидатов на оценку не было\n");
        } else {
            long sum = 0, ai = 0; int aiN = 0;
            for (EvalRow e : evals) { sum += e.totalMs; if (e.aiMs > 0) { ai += e.aiMs; aiN++; } }
            sb.append("оценено ").append(evals.size()).append(", среднее на кандидата ").append(sec(sum / evals.size()));
            if (aiN > 0) sb.append(", запросов к ИИ ").append(aiN).append(", среднее на запрос ").append(sec(ai / aiN));
            sb.append('\n');
        }

        sb.append("\n== 10 самых долгих профилей ==\n");
        rows.stream().sorted(Comparator.comparingLong(ProfileRow::openMs).reversed()).limit(10)
                .forEach(r -> sb.append(String.format(Locale.ROOT, "%8s  %-34s %s  (%s)%n",
                        sec(r.openMs()), r.id(), r.outcome(), r.catalog())));
        sb.append("\nПолная таблица по каждому профилю — в файле ").append(baseName).append(".csv\n");
        return sb.toString();
    }

    private String buildCsv() {
        StringBuilder sb = new StringBuilder("\uFEFFкаталог;профиль;итог;время_открытия_мс\n");
        for (ProfileRow r : rows) {
            sb.append(esc(r.catalog())).append(';').append(esc(r.id())).append(';')
                    .append(esc(r.outcome())).append(';').append(r.openMs()).append('\n');
        }
        sb.append("\nоценка;профиль;итог;всего_мс;из_них_ИИ_мс\n");
        for (EvalRow e : evals) {
            sb.append("оценка;").append(esc(e.id)).append(';').append(esc(e.outcome)).append(';')
                    .append(e.totalMs).append(';').append(e.aiMs).append('\n');
        }
        return sb.toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace(";", ",").replace("\n", " ");
    }
}
