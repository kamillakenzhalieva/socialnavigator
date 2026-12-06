package com.social_navigator_ar.ai.bot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.social_navigator_ar.ai.config.YandexProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Клиент Yandex Foundation Models для чат-бота: генерация ответа (YandexGPT) и векторы текста (embeddings).
 * Ключи: ai.yandex.api-key и ai.yandex.folder-id (переменные окружения YANDEX_API_KEY, YANDEX_FOLDER_ID).
 */
@Component
public class YandexLlmClient {

    private static final Logger log = LoggerFactory.getLogger(YandexLlmClient.class);
    private static final String COMPLETION = "https://llm.api.cloud.yandex.net/foundationModels/v1/completion";
    private static final String EMBEDDING = "https://llm.api.cloud.yandex.net/foundationModels/v1/textEmbedding";

    private final YandexProperties props;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public YandexLlmClient(YandexProperties props) {
        this.props = props;
    }

    public boolean isAvailable() { return props.isConfigured(); }

    /** Ответ модели. messages — список {role: system|user|assistant, text: ...}. Пусто — не удалось. */
    public Optional<String> complete(List<Map<String, String>> messages, double temperature, int maxTokens) {
        if (!isAvailable()) return Optional.empty();
        try {
            YandexProperties y = props;
            Map<String, Object> body = Map.of(
                    "modelUri", "gpt://" + y.getFolderId() + "/" + y.getModel() + "/" + y.getModelVersion(),
                    "completionOptions", Map.of("stream", false, "temperature", temperature, "maxTokens", String.valueOf(maxTokens)),
                    "messages", messages);
            JsonNode json = post(COMPLETION, body, 45);
            if (json == null) return Optional.empty();
            String text = json.path("result").path("alternatives").path(0).path("message").path("text").asText("");
            return text.isBlank() ? Optional.empty() : Optional.of(text.trim());
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            log.warn("YandexGPT (чат-бот): {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** Вектор текста. query = true — для вопроса пользователя, false — для документа базы знаний. */
    public Optional<double[]> embed(String text, boolean query) {
        if (!isAvailable() || text == null || text.isBlank()) return Optional.empty();
        try {
            YandexProperties y = props;
            String model = query ? "text-search-query" : "text-search-doc";
            Map<String, Object> body = Map.of(
                    "modelUri", "emb://" + y.getFolderId() + "/" + model + "/latest",
                    "text", text.length() > 3500 ? text.substring(0, 3500) : text);
            JsonNode json = post(EMBEDDING, body, 25);
            if (json == null || !json.path("embedding").isArray()) return Optional.empty();
            JsonNode arr = json.path("embedding");
            double[] v = new double[arr.size()];
            for (int i = 0; i < v.length; i++) v[i] = arr.get(i).asDouble();
            return Optional.of(v);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Yandex embeddings: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private JsonNode post(String url, Map<String, Object> body, int timeoutSec) throws Exception {
        YandexProperties y = props;
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .header("Authorization", "Api-Key " + y.getApiKey())
                .header("x-folder-id", y.getFolderId())
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            log.warn("Yandex API: HTTP {}", resp.statusCode());
            return null;
        }
        return mapper.readTree(resp.body());
    }
}
