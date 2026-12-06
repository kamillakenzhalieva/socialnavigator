package com.social_navigator_ar.landings.landing;

import com.social_navigator_ar.landings.auth.ProviderIdentity;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class OwnerAccessService {
    private final JdbcTemplate jdbc;

    public OwnerAccessService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long requireProvider(ProviderIdentity identity) {
        if (identity == null || !identity.isProvider()) {
            throw new AccessDeniedException("Provider profile required");
        }
        return identity.providerId();
    }

    public long requireVerifiedProvider(ProviderIdentity identity) {
        long providerId = requireProvider(identity);
        if (!identity.isVerifiedProvider()) {
            throw new AccessDeniedException("Verified provider profile required");
        }
        return providerId;
    }

    public LandingMetadata myLanding(ProviderIdentity identity) {
        long providerId = requireProvider(identity);
        String sql = """
                SELECT id, slug, published_revision_id
                FROM landings.landing
                WHERE provider_id = ?
                """;
        List<LandingMetadata> result = jdbc.query(sql, (rs, row) -> new LandingMetadata(
                rs.getObject("id", UUID.class),
                rs.getString("slug"),
                rs.getObject("published_revision_id", UUID.class)), providerId);
        return result.stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Landing not created"));
    }

    public LandingMetadata requireOwnedLanding(UUID landingId, ProviderIdentity identity) {
        long providerId = requireProvider(identity);
        String sql = """
                SELECT id, slug, published_revision_id
                FROM landings.landing
                WHERE id = ? AND provider_id = ?
                """;
        List<LandingMetadata> result = jdbc.query(sql, (rs, row) -> new LandingMetadata(
                rs.getObject("id", UUID.class),
                rs.getString("slug"),
                rs.getObject("published_revision_id", UUID.class)), landingId, providerId);
        // The same 404 for an absent ID and another provider's ID avoids leaking existence.
        return result.stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Landing not found"));
    }
}
