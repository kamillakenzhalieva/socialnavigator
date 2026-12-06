package com.social_navigator_ar.landings.landing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Component
public class DraftDocumentValidator {
    private static final Set<String> TYPES =
            Set.of("hero", "about", "methods", "services", "team", "gallery", "accessibility",
                    "faq", "contacts", "cta", "quote");
    private static final Set<String> THEMES = Set.of("blue", "violet", "teal", "warm", "graphite");
    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;

    public DraftDocumentValidator(ObjectMapper mapper, JdbcTemplate jdbc) {
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    public String validateAndSerialize(JsonNode document, long providerId) {
        if (document == null || !document.isObject() || document.path("schemaVersion").asInt(-1) != 1
                || !THEMES.contains(document.path("theme").asText())
                || !document.path("blocks").isArray()
                || document.path("blocks").size() > 30) {
            throw badRequest("Некорректная структура страницы");
        }
        Set<String> blockIds = new HashSet<>();
        for (JsonNode block : document.path("blocks")) {
            if (!block.isObject() || !block.path("id").isTextual()
                    || !blockIds.add(block.path("id").asText())
                    || !TYPES.contains(block.path("type").asText())
                    || !block.path("visible").isBoolean()
                    || !block.path("data").isObject()) {
                throw badRequest("Некорректный блок страницы");
            }
        }
        Set<UUID> mediaIds = new HashSet<>();
        collectMediaIds(document, mediaIds);
        if (mediaIds.size() > 30) {
            throw badRequest("Можно использовать не более 30 изображений");
        }
        for (UUID id : mediaIds) {
            Integer count = jdbc.queryForObject("""
                    SELECT count(*) FROM landings.media_asset
                    WHERE id = ? AND provider_id = ? AND status = 'READY'
                    """, Integer.class, id, providerId);
            if (count == null || count == 0) {
                throw badRequest("Изображение не найдено в вашей медиатеке");
            }
        }
        try {
            String json = mapper.writeValueAsString(document);
            if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 256 * 1024) {
                throw badRequest("Черновик превышает 256 КБ");
            }
            return json;
        } catch (JsonProcessingException ex) {
            throw badRequest("Не удалось прочитать черновик");
        }
    }

    private void collectMediaIds(JsonNode node, Set<UUID> ids) {
        if (node.isObject()) {
            node.properties().forEach(entry -> {
                if ((entry.getKey().endsWith("MediaId") || entry.getKey().equals("mediaId")) && !entry.getValue().isNull()
                        && !entry.getValue().asText().isBlank()) {
                    try {
                        ids.add(UUID.fromString(entry.getValue().asText()));
                    } catch (IllegalArgumentException ex) {
                        throw badRequest("Некорректный ID изображения");
                    }
                } else {
                    collectMediaIds(entry.getValue(), ids);
                }
            });
        } else if (node.isArray()) {
            node.forEach(child -> collectMediaIds(child, ids));
        }
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
