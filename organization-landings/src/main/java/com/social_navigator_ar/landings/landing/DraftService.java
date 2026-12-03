package com.social_navigator_ar.landings.landing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.social_navigator_ar.landings.auth.ProviderIdentity;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

@Service
public class DraftService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final OwnerAccessService access;
    private final DraftDocumentValidator validator;

    public DraftService(JdbcTemplate jdbc, ObjectMapper mapper, OwnerAccessService access,
                        DraftDocumentValidator validator) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.access = access;
        this.validator = validator;
    }

    public DraftView load(ProviderIdentity identity) {
        long providerId = access.requireProvider(identity);
        List<DraftView> rows = jdbc.query("""
                SELECT l.id, l.slug, l.published_revision_id, d.version, d.document, d.updated_at
                FROM landings.landing l
                JOIN landings.landing_draft d ON d.landing_id = l.id
                WHERE l.provider_id = ?
                """, (rs, row) -> map(rs), providerId);
        return rows.stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Черновик ещё не создан"));
    }

    @Transactional
    public DraftView create(ProviderIdentity identity) {
        long providerId = access.requireProvider(identity);
        UUID newId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO landings.landing(id, provider_id, created_by_user_id)
                VALUES (?, ?, ?) ON CONFLICT (provider_id) DO NOTHING
                """, newId, providerId, identity.userId());
        UUID landingId = jdbc.queryForObject(
                "SELECT id FROM landings.landing WHERE provider_id = ?", UUID.class, providerId);
        if (landingId == null) {
            throw new IllegalStateException("Не удалось создать лендинг");
        }
        ObjectNode initial = initialDocument(identity);
        jdbc.update("""
                INSERT INTO landings.landing_draft(landing_id, document, updated_by_user_id)
                VALUES (?, ?::jsonb, ?) ON CONFLICT (landing_id) DO NOTHING
                """, landingId, initial.toString(), identity.userId());
        return load(identity);
    }

    @Transactional
    public DraftView save(ProviderIdentity identity, SaveDraftRequest request) {
        long providerId = access.requireProvider(identity);
        if (request == null || request.version() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректная версия черновика");
        }
        String json = validator.validateAndSerialize(request.document(), providerId);
        int changed = jdbc.update("""
                UPDATE landings.landing_draft
                SET document = ?::jsonb, version = version + 1,
                    updated_by_user_id = ?, updated_at = now()
                WHERE landing_id = (
                    SELECT id FROM landings.landing WHERE provider_id = ?
                ) AND version = ?
                """, json, identity.userId(), providerId, request.version());
        if (changed == 0) {
            load(identity);
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Черновик изменён в другой вкладке. Обновите страницу.");
        }
        jdbc.update("UPDATE landings.landing SET updated_at = now() WHERE provider_id = ?", providerId);
        return load(identity);
    }

    private DraftView map(ResultSet rs) throws SQLException {
        try {
            JsonNode document = mapper.readTree(rs.getString("document"));
            return new DraftView(rs.getObject("id", UUID.class), rs.getString("slug"),
                    rs.getObject("published_revision_id", UUID.class) != null,
                    rs.getLong("version"), document,
                    rs.getObject("updated_at", java.time.OffsetDateTime.class));
        } catch (JsonProcessingException ex) {
            throw new SQLException("Сохранённый черновик повреждён", ex);
        }
    }

    private ObjectNode initialDocument(ProviderIdentity identity) {
        ObjectNode root = mapper.createObjectNode();
        root.put("schemaVersion", 1);
        root.put("theme", "blue");
        ArrayNode blocks = root.putArray("blocks");
        ObjectNode hero = blocks.addObject();
        hero.put("id", UUID.randomUUID().toString());
        hero.put("type", "hero");
        hero.put("visible", true);
        ObjectNode data = hero.putObject("data");
        data.put("title", identity.displayName() != null && !identity.displayName().isBlank()
                ? identity.displayName() : identity.userName());
        data.put("subtitle", "Добро пожаловать на нашу страницу");
        data.put("contactPhone", identity.contactPhone() == null ? "" : identity.contactPhone());
        data.put("contactEmail", identity.contactEmail() == null ? identity.email() : identity.contactEmail());
        data.put("address", identity.legalAddress() == null ? "" : identity.legalAddress());
        data.put("websiteUrl", "");
        data.put("socialUrl", "");
        ObjectNode about = blocks.addObject();
        about.put("id", UUID.randomUUID().toString());
        about.put("type", "about");
        about.put("visible", true);
        about.putObject("data").put("title", "О нас").put("text", "");
        return root;
    }
}
