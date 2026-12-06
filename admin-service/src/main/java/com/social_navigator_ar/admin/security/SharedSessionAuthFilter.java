package com.social_navigator_ar.admin.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Вход администратора: сервис не имеет своей формы логина, а читает общую сессию основного сервиса
 * (Spring Session JDBC, cookie SESSION → таблица spring_session → users) — так же, как events-digest
 * и organization-landings. Роли берутся из БД на каждый запрос, поэтому лишение прав действует сразу.
 * Неподтверждённые звонком пользователи (verified = false) не авторизуются.
 */
@Component
public class SharedSessionAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(SharedSessionAuthFilter.class);
    private static final String COOKIE = "SESSION";

    private final JdbcTemplate jdbc;

    public SharedSessionAuthFilter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String cookie = cookie(request);
            if (cookie != null) {
                try {
                    authenticate(cookie);
                } catch (IllegalArgumentException ignored) {
                    // cookie не Base64 — считаем запрос анонимным
                } catch (DataAccessException e) {
                    log.warn("Общая сессия недоступна, запрос анонимный: {}", e.getMessage());
                }
            }
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String cookieValue) {
        String sessionId = new String(Base64.getDecoder().decode(cookieValue.trim()), StandardCharsets.UTF_8);
        if (sessionId.isBlank()) return;
        List<UsernamePasswordAuthenticationToken> found = jdbc.query("""
                SELECT u.email, u.is_admin, u.is_super_admin
                FROM public.spring_session s
                JOIN public.users u ON u.email = s.principal_name
                WHERE s.session_id = ? AND s.expiry_time > ? AND u.verified = true
                """, (rs, i) -> {
            List<GrantedAuthority> roles = new ArrayList<>();
            if (rs.getBoolean("is_admin")) {
                roles.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
                if (rs.getBoolean("is_super_admin")) roles.add(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
            } else {
                roles.add(new SimpleGrantedAuthority("ROLE_USER"));
            }
            return UsernamePasswordAuthenticationToken.authenticated(rs.getString("email"), null, roles);
        }, sessionId, System.currentTimeMillis());
        if (!found.isEmpty()) SecurityContextHolder.getContext().setAuthentication(found.get(0));
    }

    private static String cookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) if (COOKIE.equals(c.getName())) return c.getValue();
        return null;
    }
}
