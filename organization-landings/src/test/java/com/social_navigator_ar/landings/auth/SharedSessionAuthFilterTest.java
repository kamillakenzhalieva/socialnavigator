package com.social_navigator_ar.landings.auth;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SharedSessionAuthFilterTest {
    private final SharedSessionReader reader = mock(SharedSessionReader.class);
    private final SharedSessionAuthFilter filter = new SharedSessionAuthFilter(reader, "SESSION");

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void verifiedProviderGetsOwnerAndPublicationAuthorities() throws Exception {
        ProviderIdentity identity = new ProviderIdentity(7L, "owner@example.org", "Owner",
                "ORGANIZATION", 42L, "ORGANIZATION", "VERIFIED", "Center", null, null, null);
        when(reader.resolve("encoded-session")).thenReturn(Optional.of(identity));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("SESSION", "encoded-session"));

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertInstanceOf(LandingPrincipal.class, auth.getPrincipal());
        assertTrue(auth.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_VERIFIED_PROVIDER")));
    }

    @Test
    void missingSessionDoesNotAuthenticate() throws Exception {
        filter.doFilter(new MockHttpServletRequest(),
                new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(reader).resolve(null);
    }
}
