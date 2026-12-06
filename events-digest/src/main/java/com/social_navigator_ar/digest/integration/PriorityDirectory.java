package com.social_navigator_ar.digest.integration;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.Set;
import java.util.HashSet;

/** Read priority from the shared main-service schema, when it is available. */
@Repository
public class PriorityDirectory {
    private final JdbcTemplate jdbc;
    public PriorityDirectory(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Set<Long> activeProviderIds() {
        Integer columns = jdbc.queryForObject("""
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'provider_profiles' AND column_name = 'priority_until'
                """, Integer.class);
        if (columns == null || columns == 0) return Set.of();
        return new HashSet<>(jdbc.queryForList("""
                SELECT p.id FROM public.provider_profiles p
                JOIN public.markers m ON m.id = p.marker_id
                WHERE p.verification_status = 'VERIFIED' AND m.published = true AND p.priority_until > CURRENT_TIMESTAMP
                """, Long.class));
    }
}
