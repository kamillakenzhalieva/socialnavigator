package com.social_navigator_ar.ai.session;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Читает общую сессию основного сервиса (Spring Session JDBC, cookie SESSION) — тем же способом,
 * что events-digest и organization-landings. Только чтение; собственных сессий сервис не создаёт.
 * Гость (нет cookie / сессия истекла) — это не ошибка: бот работает и для гостей.
 */
@Component
public class SharedSession {

    private static final Logger log = LoggerFactory.getLogger(SharedSession.class);
    private static final String COOKIE = "SESSION";

    public record User(long id, String email, String name, boolean admin) { }

    private final JdbcTemplate jdbc;

    public SharedSession(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<User> currentUser(HttpServletRequest request) {
        String cookie = cookieValue(request);
        if (cookie == null) return Optional.empty();
        try {
            String sessionId = new String(Base64.getDecoder().decode(cookie.trim()), StandardCharsets.UTF_8);
            if (sessionId.isBlank()) return Optional.empty();
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT principal_name, expiry_time FROM public.spring_session WHERE session_id = ?", sessionId);
            if (rows.isEmpty()) return Optional.empty();
            Object expiry = rows.get(0).get("expiry_time");
            if (expiry instanceof Number n && n.longValue() < System.currentTimeMillis()) return Optional.empty();
            Object principal = rows.get(0).get("principal_name");
            if (principal == null) return Optional.empty();
            List<User> users = jdbc.query(
                    "SELECT id, email, name, is_admin FROM public.users WHERE email = ? AND verified = true",
                    (rs, i) -> new User(rs.getLong("id"), rs.getString("email"), rs.getString("name"), rs.getBoolean("is_admin")),
                    principal.toString());
            return users.stream().findFirst();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        } catch (DataAccessException e) {
            log.warn("Общая сессия недоступна, запрос обрабатывается как гостевой: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static String cookieValue(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (COOKIE.equals(c.getName())) return c.getValue();
        }
        return null;
    }
}
