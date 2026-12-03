package com.social_navigator_ar.digest.integration;

import com.social_navigator_ar.digest.config.DigestProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Читает общую cookie сессии основного сервиса и наполняет SecurityContext дайджеста.
 * Своей формы логина у дайджеста нет: выход из основного сервиса сразу лишает доступа.
 */
public class SharedSessionAuthFilter extends OncePerRequestFilter {

    private final SharedSessionService sessionService;
    private final DigestProperties properties;

    public SharedSessionAuthFilter(SharedSessionService sessionService, DigestProperties properties) {
        this.sessionService = sessionService;
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            String cookieValue = extractSessionCookie(request);
            Optional<DigestUser> user = sessionService.resolveUserCached(cookieValue);
            user.ifPresent(this::authenticate);
        }
        chain.doFilter(request, response);
    }

    private String extractSessionCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        String name = properties.getSessionCookieName();
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void authenticate(DigestUser user) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        if (user.admin()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }
        if (user.isVerifiedProvider()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_PROVIDER"));
        }
        DigestPrincipal principal = new DigestPrincipal(user, authorities);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
