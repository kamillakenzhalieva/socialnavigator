package com.social_navigator_ar.landings.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class SharedSessionAuthFilter extends OncePerRequestFilter {
    private final SharedSessionReader reader;
    private final String cookieName;

    public SharedSessionAuthFilter(SharedSessionReader reader,
                                   @Value("${landings.session.cookie-name:SESSION}") String cookieName) {
        this.reader = reader;
        this.cookieName = cookieName;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String value = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (cookieName.equals(cookie.getName())) {
                    value = cookie.getValue();
                    break;
                }
            }
        }
        reader.resolve(value).ifPresent(identity -> {
            List<SimpleGrantedAuthority> authorities = new ArrayList<>();
            authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
            if (identity.isProvider()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_PROVIDER"));
            }
            if (identity.isVerifiedProvider()) {
                authorities.add(new SimpleGrantedAuthority("ROLE_VERIFIED_PROVIDER"));
            }
            LandingPrincipal principal = new LandingPrincipal(identity);
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(principal, null, authorities));
        });
        chain.doFilter(request, response);
    }
}
