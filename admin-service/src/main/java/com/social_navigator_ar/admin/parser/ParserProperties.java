package com.social_navigator_ar.admin.parser;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@ConfigurationProperties(prefix = "parser")
public class ParserProperties {

    private boolean demoMode = false;
    private int minScore = 50;
    private int requestDelayMs = 1500;
    private int maxProfilesPerRun = 40;

    private final Yandex yandex = new Yandex();
    private final Profi profi = new Profi();

    public static class Yandex {
        private String apiKey = "";
        private String folderId = "";
        private String model = "yandexgpt-lite";
        private String modelVersion = "latest";
        private int maxCallsPerRun = 60;

        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getFolderId() { return folderId; }
        public void setFolderId(String folderId) { this.folderId = folderId; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public String getModelVersion() { return modelVersion; }
        public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
        public int getMaxCallsPerRun() { return maxCallsPerRun; }
        public void setMaxCallsPerRun(int maxCallsPerRun) { this.maxCallsPerRun = maxCallsPerRun; }
        public boolean isConfigured() {
            return apiKey != null && !apiKey.isBlank()
                    && folderId != null && !folderId.isBlank();
        }
    }

    public static class Profi {
        private boolean enabled = true;

        /**
         * ВАЖНО: можно указывать URL как с параметром ?seamless=1&tabName=PROFILES,
         * так и без него — код сам добавит параметр, если его нет.
         */
        private List<String> rootUrls = new ArrayList<>(List.of(
                "https://profi.ru/geo-astrahan/repetitor/psihologia/",
                "https://profi.ru/geo-astrahan/logoped/",
                "https://profi.ru/geo-astrahan/defektolog/"
        ));

        private String userAgent =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                        + "AppleWebKit/537.36 (KHTML, like Gecko) "
                        + "Chrome/131.0.0.0 Safari/537.36";

        // ---- настройки браузера и сети (если Профи.ру не открывается: ERR_TIMED_OUT и т.п.) ----
        /** false — окно браузера видно (удобно для отладки и иногда обходит блокировку headless). */
        private boolean headless = true;
        /** "chrome" или "msedge" — запускать УСТАНОВЛЕННЫЙ в системе браузер вместо встроенного Chromium. */
        private String browserChannel = "";
        /** Прокси, например http://127.0.0.1:8080 или socks5://host:1080 (пусто — без прокси). */
        private String proxy = "";
        private String proxyUsername = "";
        private String proxyPassword = "";
        /** Дополнительные ключи Chromium, например --disable-http2. */
        private List<String> browserArgs = new ArrayList<>();
        /** Таймаут открытия страницы и число попыток при сетевой ошибке. */
        private int navigationTimeoutMs = 45_000;
        private int navigationRetries = 3;
        /** Сколько разделов подряд могут не открыться по сети, прежде чем запуск остановится с понятной ошибкой. */
        private int abortAfterNetworkFailures = 2;
        /** Предохранитель от «бесконечной» работы: сколько минут максимум тратить на один каталог. */
        private int maxMinutesPerCatalog = 20;
        /** Куда писать отчёты разработчика о времени работы парсера. */
        private String reportDir = "parser-reports";

        public int getMaxMinutesPerCatalog() { return Math.max(1, maxMinutesPerCatalog); }
        public void setMaxMinutesPerCatalog(int v) { this.maxMinutesPerCatalog = v; }
        public String getReportDir() { return reportDir == null || reportDir.isBlank() ? "parser-reports" : reportDir; }
        public void setReportDir(String reportDir) { this.reportDir = reportDir; }

        public boolean isHeadless() { return headless; }
        public void setHeadless(boolean headless) { this.headless = headless; }
        public String getBrowserChannel() { return browserChannel == null ? "" : browserChannel; }
        public void setBrowserChannel(String browserChannel) { this.browserChannel = browserChannel; }
        public String getProxy() { return proxy == null ? "" : proxy; }
        public void setProxy(String proxy) { this.proxy = proxy; }
        public String getProxyUsername() { return proxyUsername == null ? "" : proxyUsername; }
        public void setProxyUsername(String proxyUsername) { this.proxyUsername = proxyUsername; }
        public String getProxyPassword() { return proxyPassword == null ? "" : proxyPassword; }
        public void setProxyPassword(String proxyPassword) { this.proxyPassword = proxyPassword; }
        public List<String> getBrowserArgs() { return browserArgs; }
        public void setBrowserArgs(List<String> browserArgs) { this.browserArgs = browserArgs; }
        public int getNavigationTimeoutMs() { return navigationTimeoutMs; }
        public void setNavigationTimeoutMs(int navigationTimeoutMs) { this.navigationTimeoutMs = navigationTimeoutMs; }
        public int getNavigationRetries() { return Math.max(1, navigationRetries); }
        public void setNavigationRetries(int navigationRetries) { this.navigationRetries = navigationRetries; }
        public int getAbortAfterNetworkFailures() { return Math.max(1, abortAfterNetworkFailures); }
        public void setAbortAfterNetworkFailures(int v) { this.abortAfterNetworkFailures = v; }

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        public List<String> getRootUrls() { return rootUrls; }
        public void setRootUrls(List<String> rootUrls) { this.rootUrls = rootUrls; }
        public String getUserAgent() { return userAgent; }
        public void setUserAgent(String userAgent) { this.userAgent = userAgent; }
    }


    public boolean isDemoMode() { return demoMode; }
    public void setDemoMode(boolean demoMode) { this.demoMode = demoMode; }
    public int getMinScore() { return minScore; }
    public void setMinScore(int minScore) { this.minScore = minScore; }
    public int getRequestDelayMs() { return requestDelayMs; }
    public void setRequestDelayMs(int requestDelayMs) { this.requestDelayMs = requestDelayMs; }
    public int getMaxProfilesPerRun() { return maxProfilesPerRun; }
    public void setMaxProfilesPerRun(int maxProfilesPerRun) { this.maxProfilesPerRun = maxProfilesPerRun; }
    public Yandex getYandex() { return yandex; }
    public Profi getProfi() { return profi; }
}