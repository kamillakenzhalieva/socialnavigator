package com.social_navigator_ar.landings.auth;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

@Service
public class SharedSessionReader {
    private final JdbcTemplate jdbc;

    public SharedSessionReader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<ProviderIdentity> resolve(String cookieValue) {
        Optional<String> sessionId = decodeSessionId(cookieValue);
        if (sessionId.isEmpty()) {
            return Optional.empty();
        }
        try {
            // Read public tables explicitly: Flyway's search_path is landings.
            String sql = """
                    SELECT u.id AS user_id, u.email, u.name AS user_name, u.account_type,
                           p.id AS provider_id, p.type AS provider_type,
                           p.verification_status, p.display_name,
                           p.contact_phone, p.contact_email, p.legal_address
                    FROM public.spring_session s
                    JOIN public.users u ON u.email = s.principal_name
                    LEFT JOIN public.provider_profiles p ON p.user_id = u.id
                    WHERE s.session_id = ? AND s.expiry_time > ?
                    """;
            List<ProviderIdentity> users = jdbc.query(sql, (rs, row) -> new ProviderIdentity(
                    rs.getLong("user_id"),
                    rs.getString("email"),
                    rs.getString("user_name"),
                    rs.getString("account_type"),
                    rs.getObject("provider_id") == null ? null : rs.getLong("provider_id"),
                    rs.getString("provider_type"),
                    rs.getString("verification_status"),
                    rs.getString("display_name"),
                    rs.getString("contact_phone"),
                    rs.getString("contact_email"),
                    rs.getString("legal_address")
            ), sessionId.get(), System.currentTimeMillis());
            return users.stream().findFirst();
        } catch (DataAccessException ex) {
            // A missing or unavailable shared session must never grant access.
            return Optional.empty();
        }
    }

    static Optional<String> decodeSessionId(String cookieValue) {
        if (cookieValue == null || cookieValue.isBlank()) {
            return Optional.empty();
        }
        try {
            String value = new String(Base64.getDecoder().decode(cookieValue.trim()), StandardCharsets.UTF_8);
            return value.matches("[0-9a-fA-F-]{36}") ? Optional.of(value) : Optional.empty();
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
