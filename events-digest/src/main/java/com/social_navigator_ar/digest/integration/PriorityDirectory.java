package com.social_navigator_ar.digest.integration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads active priority placements from the shared main-service schema. */
@Repository
public class PriorityDirectory {
    private static final Logger log = LoggerFactory.getLogger(PriorityDirectory.class);
    private final JdbcTemplate jdbc;

    public PriorityDirectory(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public record ActivePriority(Set<Long> providerIds, Set<Long> userIds, Set<Long> markerIds) {
        public static ActivePriority empty() { return new ActivePriority(Set.of(), Set.of(), Set.of()); }
        public boolean matches(Long providerProfileId, Long organizerUserId, Long markerId) {
            return (providerProfileId != null && providerIds.contains(providerProfileId))
                    || (organizerUserId != null && userIds.contains(organizerUserId))
                    || (markerId != null && markerIds.contains(markerId));
        }
    }

    public ActivePriority active() {
        try {
            Integer columns = jdbc.queryForObject("""
                    SELECT count(*) FROM information_schema.columns
                    WHERE table_schema = 'public' AND table_name = 'provider_profiles' AND column_name = 'priority_until'
                    """, Integer.class);
            if (columns == null || columns == 0) return ActivePriority.empty();
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    SELECT p.id AS provider_id, p.user_id AS user_id, p.marker_id AS marker_id
                    FROM public.provider_profiles p
                    LEFT JOIN public.markers m ON m.id = p.marker_id
                    WHERE p.verification_status = 'VERIFIED'
                      AND p.priority_until IS NOT NULL AND p.priority_until > CURRENT_TIMESTAMP
                      AND (p.marker_id IS NULL OR m.published = true)
                    """);
            Set<Long> providers = new HashSet<>(), users = new HashSet<>(), markers = new HashSet<>();
            for (Map<String, Object> row : rows) {
                if (row.get("provider_id") != null) providers.add(((Number) row.get("provider_id")).longValue());
                if (row.get("user_id") != null) users.add(((Number) row.get("user_id")).longValue());
                if (row.get("marker_id") != null) markers.add(((Number) row.get("marker_id")).longValue());
            }
            return new ActivePriority(Set.copyOf(providers), Set.copyOf(users), Set.copyOf(markers));
        } catch (Exception e) {
            log.warn("Could not read active priority placements: {}", e.getMessage());
            return ActivePriority.empty();
        }
    }

    /** Compatibility with earlier callers. */
    public Set<Long> activeProviderIds() { return active().providerIds(); }
}
