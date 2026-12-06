package com.social_navigator_ar.admin.parser;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Живая статистика текущего запуска парсера. Её пишут рабочий поток (ImportService, ProfiScraper, HhClient),
 * а читает страница «Импорт данных» через /admin/import/status — чтобы администратор видел, что парсер
 * не завис: идёт время, растут счётчики, а «последняя активность» обновляется.
 */
public class ImportProgress {

    private volatile boolean running;
    private volatile String trigger = "";
    private volatile long startedAt;
    private volatile long lastActivity;
    private volatile String stage = "";
    private volatile String detail = "";
    private volatile String section = "";

    private final AtomicInteger sectionIndex = new AtomicInteger();
    private final AtomicInteger sectionsTotal = new AtomicInteger();
    private final AtomicInteger opened = new AtomicInteger();      // профилей открыто и проверено
    private final AtomicInteger accepted = new AtomicInteger();    // из них принято как кандидаты
    private final AtomicInteger rejectedProfiles = new AtomicInteger();
    private final AtomicInteger known = new AtomicInteger();       // пропущено: уже есть в базе
    private final AtomicInteger candidates = new AtomicInteger();  // всего кандидатов к оценке
    private final AtomicInteger processed = new AtomicInteger();   // оценено кандидатов
    private final AtomicInteger aiCalls = new AtomicInteger();

    public synchronized void begin(String trigger) {
        this.trigger = trigger == null ? "" : trigger;
        sectionIndex.set(0); sectionsTotal.set(0);
        opened.set(0); accepted.set(0); rejectedProfiles.set(0); known.set(0);
        candidates.set(0); processed.set(0); aiCalls.set(0);
        section = ""; detail = ""; stage = "Запуск";
        startedAt = System.currentTimeMillis();
        lastActivity = startedAt;
        running = true;
    }

    public void end() {
        running = false;
        stage = "";
        detail = "";
        touch();
    }

    public void touch() { lastActivity = System.currentTimeMillis(); }

    public void stage(String s) { stage = s; detail = ""; touch(); }
    public void detail(String d) { detail = d; touch(); }

    public void section(String name, int index, int total) {
        section = name; sectionIndex.set(index); sectionsTotal.set(total); touch();
    }

    /** Профиль открыт и проверен (accepted — стал кандидатом). */
    public void profileChecked(boolean accepted) {
        opened.incrementAndGet();
        if (accepted) this.accepted.incrementAndGet(); else rejectedProfiles.incrementAndGet();
        touch();
    }

    public void knownSkipped() { known.incrementAndGet(); touch(); }
    public void setCandidates(int n) { candidates.set(n); processed.set(0); touch(); }
    public void candidateProcessed() { processed.incrementAndGet(); touch(); }
    public void aiCall() { aiCalls.incrementAndGet(); touch(); }

    public int getOpened() { return opened.get(); }
    public int getAiCalls() { return aiCalls.get(); }
    public boolean isRunning() { return running; }

    public Map<String, Object> snapshot() {
        long now = System.currentTimeMillis();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("running", running);
        m.put("trigger", trigger);
        m.put("elapsedSec", running ? (now - startedAt) / 1000 : 0);
        m.put("idleSec", running ? (now - lastActivity) / 1000 : 0);
        m.put("stage", stage);
        m.put("detail", detail);
        m.put("section", section);
        m.put("sectionIndex", sectionIndex.get());
        m.put("sectionsTotal", sectionsTotal.get());
        m.put("opened", opened.get());
        m.put("accepted", accepted.get());
        m.put("rejectedProfiles", rejectedProfiles.get());
        m.put("known", known.get());
        m.put("candidates", candidates.get());
        m.put("processed", processed.get());
        m.put("aiCalls", aiCalls.get());
        return m;
    }
}
