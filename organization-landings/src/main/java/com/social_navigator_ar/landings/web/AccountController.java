package com.social_navigator_ar.landings.web;

import com.social_navigator_ar.landings.auth.LandingPrincipal;
import com.social_navigator_ar.landings.auth.ProviderIdentity;
import com.social_navigator_ar.landings.landing.LandingMetadata;
import com.social_navigator_ar.landings.landing.OwnerAccessService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/landings/api")
public class AccountController {
    private final OwnerAccessService access;

    public AccountController(OwnerAccessService access) {
        this.access = access;
    }

    @GetMapping("/me")
    public ProviderIdentity me(@AuthenticationPrincipal LandingPrincipal principal) {
        return principal.identity();
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @GetMapping("/my/landing")
    public LandingMetadata myLanding(@AuthenticationPrincipal LandingPrincipal principal) {
        return access.myLanding(principal.identity());
    }

    @GetMapping("/landings/{id}")
    public LandingMetadata ownedLanding(@PathVariable UUID id,
            @AuthenticationPrincipal LandingPrincipal principal) {
        return access.requireOwnedLanding(id, principal.identity());
    }
}
