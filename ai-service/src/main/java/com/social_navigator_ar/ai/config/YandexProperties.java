package com.social_navigator_ar.ai.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Ключи Yandex Foundation Models (ai.yandex.*).
 * Можно задать в application.properties:
 *   ai.yandex.api-key=...
 *   ai.yandex.folder-id=...
 * или переменными окружения YANDEX_API_KEY / YANDEX_FOLDER_ID.
 */
@ConfigurationProperties(prefix = "ai.yandex")
public class YandexProperties {

    private static final Logger log = LoggerFactory.getLogger(YandexProperties.class);

    private String apiKey = "";
    private String folderId = "";
    private String model = "aliceai-llm";
    private String modelVersion = "latest";

    @PostConstruct
    void logStatus() {
        // Подхват env, если в properties пусто
        if (isBlank(apiKey)) {
            String env = System.getenv("YANDEX_API_KEY");
            if (!isBlank(env)) apiKey = env.trim();
        }
        if (isBlank(folderId)) {
            String env = System.getenv("YANDEX_FOLDER_ID");
            if (!isBlank(env)) folderId = env.trim();
        }
        if (isConfigured()) {
            String masked = apiKey.length() <= 8 ? "***" : apiKey.substring(0, 4) + "…" + apiKey.substring(apiKey.length() - 4);
            log.info("Yandex LLM: ключи найдены (api-key={}, folder-id={}, model={})",
                    masked, folderId, model);
        } else {
            log.warn("Yandex LLM: ключи НЕ найдены. Проверьте ai.yandex.api-key и ai.yandex.folder-id "
                    + "в ai-service/src/main/resources/application.properties "
                    + "(или переменные окружения YANDEX_API_KEY / YANDEX_FOLDER_ID). "
                    + "Бот работает только по базе знаний сайта.");
        }
    }

    public boolean isConfigured() {
        return !isBlank(apiKey) && !isBlank(folderId);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey == null ? "" : apiKey.trim(); }
    public String getFolderId() { return folderId; }
    public void setFolderId(String folderId) { this.folderId = folderId == null ? "" : folderId.trim(); }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
}
