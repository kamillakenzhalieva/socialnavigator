package com.social_navigator_ar.digest.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Читает общую сессию основного сервиса (Spring Session JDBC) и связанные данные пользователя.
 * Работает только на чтение, собственных сущностей основного сервиса не создаёт.
 */
@Service
public class SharedSessionService {

    private static final Logger log = LoggerFactory.getLogger(SharedSessionService.class);

    /** Кэш пользователя по session_id, чтобы не ходить в БД на каждый запрос. */
    private static final long CACHE_TTL_MILLIS = 30_000L;

    private final JdbcTemplate jdbcTemplate;
    private final Map<String, CachedUser> cache = new ConcurrentHashMap<>();

    public SharedSessionService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Декодирует значение cookie сессии (Base64) в идентификатор сессии.
     */
    public Optional<String> decodeSessionId(String cookieValue) {
        if (cookieValue == null || cookieValue.isBlank()) {
            return Optional.empty();
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(cookieValue.trim());
            String sessionId = new String(decoded, StandardCharsets.UTF_8);
            return sessionId.isBlank() ? Optional.empty() : Optional.of(sessionId);
        } catch (IllegalArgumentException ex) {
            log.debug("Cookie сессии не является Base64: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * По session_id находит логин (PRINCIPAL_NAME) в общей таблице сессий.
     */
    public Optional<String> resolvePrincipalName(String sessionId) {
        String sql = "SELECT principal_name, expiry_time FROM spring_session WHERE session_id = ?";
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, sessionId);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> row = rows.get(0);
        Object expiry = row.get("expiry_time");
        if (expiry instanceof Number number && number.longValue() < System.currentTimeMillis()) {
            return Optional.empty();
        }
        Object principal = row.get("principal_name");
        return principal == null ? Optional.empty() : Optional.of(principal.toString());
    }

    /**
     * Загружает пользователя основного сервиса по email (PRINCIPAL_NAME темы).
     */
    public Optional<DigestUser> loadUser(String email) {
        String sql = """
                SELECT u.id            AS user_id,
                       u.name          AS user_name,
                       u.email         AS user_email,
                       u.is_admin      AS is_admin,
                       u.account_type  AS account_type,
                       p.id            AS provider_id,
                       p.type          AS provider_type,
                       p.verification_status AS verification_status,
                       p.display_name  AS display_name,
                       p.marker_id     AS marker_id
                FROM users u
                LEFT JOIN provider_profiles p ON p.user_id = u.id
                WHERE u.email = ?
                """;
        List<DigestUser> users = jdbcTemplate.query(sql, (rs, rowNum) -> new DigestUser(
                rs.getLong("user_id"),
                rs.getString("user_email"),
                rs.getString("user_name"),
                rs.getBoolean("is_admin"),
                rs.getString("account_type"),
                rs.getObject("provider_id") == null ? null : rs.getLong("provider_id"),
                rs.getString("provider_type"),
                "VERIFIED".equals(rs.getString("verification_status")),
                rs.getString("display_name"),
                rs.getObject("marker_id") == null ? null : rs.getLong("marker_id")
        ), email);
        return users.stream().findFirst();
    }

    /**
     * Полный путь: cookie -> session_id -> principal_name -> DigestUser.
     * Если таблицы основного сервиса ещё не созданы (сессии не переведены на БД),
     * запрос считается анонимным, а не падает с 500.
     */
    public Optional<DigestUser> resolveUser(String cookieValue) {
        try {
            return decodeSessionId(cookieValue)
                    .flatMap(this::resolvePrincipalName)
                    .flatMap(this::loadUser);
        } catch (DataAccessException ex) {
            log.warn("Общая сессия недоступна, запрос обрабатывается как анонимный: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Полный путь с кэшированием по значению cookie.
     */
    public Optional<DigestUser> resolveUserCached(String cookieValue) {
        if (cookieValue == null || cookieValue.isBlank()) {
            return Optional.empty();
        }
        CachedUser cached = cache.get(cookieValue);
        if (cached != null && !cached.isExpired()) {
            return Optional.ofNullable(cached.user());
        }
        Optional<DigestUser> resolved = resolveUser(cookieValue);
        cache.put(cookieValue, new CachedUser(resolved.orElse(null), System.currentTimeMillis() + CACHE_TTL_MILLIS));
        return resolved;
    }

    private record CachedUser(DigestUser user, long expiresAt) {
        boolean isExpired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}
