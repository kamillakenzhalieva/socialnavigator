package com.social_navigator_ar.landings.auth;

import java.security.Principal;

public record LandingPrincipal(ProviderIdentity identity) implements Principal {
    @Override
    public String getName() {
        return identity.email();
    }
}
