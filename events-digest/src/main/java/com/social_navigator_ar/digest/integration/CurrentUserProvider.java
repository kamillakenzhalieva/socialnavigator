package com.social_navigator_ar.digest.integration;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Порт доступа к текущему пользователю.
 * Бизнес-логика дайджеста получает пользователя только через этот порт
 * и не зависит от способа авторизации (общая сессия сейчас, REST/JWT позже).
 */
@Component
public class CurrentUserProvider {

    public Optional<DigestUser> current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof DigestPrincipal digestPrincipal) {
            return Optional.of(digestPrincipal.user());
        }
        return Optional.empty();
    }

    public DigestUser require() {
        return current().orElseThrow(() -> new IllegalStateException("Пользователь не авторизован"));
    }

    public boolean isAnonymous() {
        return current().isEmpty();
    }
}
