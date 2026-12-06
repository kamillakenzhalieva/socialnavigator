package com.social_navigator_ar.ai.bot;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Источник знаний об организациях и специалистах (только published).
 * Подтягиваем карточку, отзывы и текст опубликованного лендинга.
 */
@Component
public class MarkerSource {

    public record MarkerInfo(
            Long id,
            String name,
            String address,
            String diagnosis,
            String age,
            String phone,
            String email,
            Integer views,
            String reviewsSummary,
            String landingSlug,
            String landingText
    ) { }

    private final JdbcTemplate jdbc;

    public MarkerSource(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<MarkerInfo> published() {
        String sql = """
                SELECT m.id, m.name, m.address, m.diagnosis, m.age, m.phone, m.email, m.views,
                       (SELECT string_agg(x.piece, ' || ')
                        FROM (
                            SELECT ('оценка ' || r.rating || ': ' || left(r.text, 180)) AS piece
                            FROM public.reviews r
                            WHERE r.marker_id = m.id
                              AND r.status IN ('PUBLISHED', 'HIDDEN')
                            ORDER BY r.created_at DESC NULLS LAST
                            LIMIT 5
                        ) x) AS reviews_summary,
                       l.slug AS landing_slug,
                       (SELECT left(regexp_replace(rev.document::text, '[{}\\[\\]\"\\\\]', ' ', 'g'), 1200)
                        FROM landings.landing_revision rev
                        WHERE rev.id = l.published_revision_id
                        LIMIT 1) AS landing_text
                FROM public.markers m
                LEFT JOIN public.provider_profiles pp ON pp.marker_id = m.id
                LEFT JOIN landings.landing l ON l.provider_id = pp.id AND l.published_revision_id IS NOT NULL
                WHERE m.published = true
                ORDER BY m.id
                """;
        try {
            return jdbc.query(sql, (rs, i) -> new MarkerInfo(
                    rs.getLong("id"),
                    rs.getString("name"),
                    rs.getString("address"),
                    rs.getString("diagnosis"),
                    rs.getString("age"),
                    rs.getString("phone"),
                    rs.getString("email"),
                    (Integer) rs.getObject("views"),
                    rs.getString("reviews_summary"),
                    rs.getString("landing_slug"),
                    rs.getString("landing_text")
            ));
        } catch (Exception e) {
            // Если схема landings ещё не поднята — fallback без лендингов
            return jdbc.query(
                    "SELECT id, name, address, diagnosis, age, phone, email, views FROM public.markers WHERE published = true ORDER BY id",
                    (rs, i) -> new MarkerInfo(
                            rs.getLong("id"), rs.getString("name"), rs.getString("address"),
                            rs.getString("diagnosis"), rs.getString("age"), rs.getString("phone"),
                            rs.getString("email"), (Integer) rs.getObject("views"),
                            null, null, null));
        }
    }
}
