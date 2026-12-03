package com.social_navigator_ar.digest.integration;

import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.List;

/**
 * Principal для SecurityContext дайджеста. Содержит данные пользователя основного сервиса.
 */
public class DigestPrincipal implements java.security.Principal {

    private final DigestUser user;
    private final Collection<? extends GrantedAuthority> authorities;

    public DigestPrincipal(DigestUser user, Collection<? extends GrantedAuthority> authorities) {
        this.user = user;
        this.authorities = List.copyOf(authorities);
    }

    public DigestUser user() {
        return user;
    }

    public Collection<? extends GrantedAuthority> authorities() {
        return authorities;
    }

    @Override
    public String getName() {
        return user.email();
    }
}
