package com.social_navigator_ar.landings.landing;

import com.social_navigator_ar.landings.auth.ProviderIdentity;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OwnerAccessServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final OwnerAccessService access = new OwnerAccessService(jdbc);

    @Test
    void rejectsAnUnverifiedProviderForPublication() {
        assertThrows(AccessDeniedException.class,
                () -> access.requireVerifiedProvider(identity(11L, "PENDING")));
        assertEquals(11L, access.requireVerifiedProvider(identity(11L, "VERIFIED")));
    }

    @Test
    void neverFallsBackToAnUnscopedLandingLookup() {
        UUID id = UUID.randomUUID();
        assertThrows(ResponseStatusException.class,
                () -> access.requireOwnedLanding(id, identity(11L, "VERIFIED")));
        verify(jdbc).query(contains("WHERE id = ? AND provider_id = ?"),
                any(RowMapper.class), eq(id), eq(11L));
    }

    @Test
    void providerWithoutAProfileCannotReadLandings() {
        assertThrows(AccessDeniedException.class,
                () -> access.myLanding(identity(null, null)));
        verifyNoInteractions(jdbc);
    }

    private ProviderIdentity identity(Long providerId, String verification) {
        return new ProviderIdentity(1L, "user@example.org", "User", "ORGANIZATION", providerId,
                "ORGANIZATION", verification, "Provider", null, null, null);
    }
}
