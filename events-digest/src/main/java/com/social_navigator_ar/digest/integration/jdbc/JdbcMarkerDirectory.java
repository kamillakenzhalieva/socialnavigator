package com.social_navigator_ar.digest.integration.jdbc;

import com.social_navigator_ar.digest.integration.MarkerDirectory;
import com.social_navigator_ar.digest.integration.MarkerInfo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Чтение точек на карте из общей таблицы markers (read-only).
 */
@Repository
public class JdbcMarkerDirectory implements MarkerDirectory {

    private final JdbcTemplate jdbcTemplate;

    public JdbcMarkerDirectory(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<MarkerInfo> findById(Long id) {
        String sql = "SELECT id, name, address, latitude, longitude FROM markers WHERE id = ?";
        List<MarkerInfo> rows = jdbcTemplate.query(sql, (rs, rowNum) -> new MarkerInfo(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("address"),
                rs.getObject("latitude") == null ? null : rs.getDouble("latitude"),
                rs.getObject("longitude") == null ? null : rs.getDouble("longitude")
        ), id);
        return rows.stream().findFirst();
    }

    @Override
    public List<MarkerInfo> findPublished(String query, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, name, address, latitude, longitude FROM markers WHERE published = true");
        List<Object> params = new ArrayList<>();
        if (query != null && !query.isBlank()) {
            sql.append(" AND (LOWER(name) LIKE ? OR LOWER(COALESCE(address, '')) LIKE ?)");
            String like = "%" + query.trim().toLowerCase() + "%";
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY name LIMIT ?");
        params.add(limit);
        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> new MarkerInfo(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("address"),
                rs.getObject("latitude") == null ? null : rs.getDouble("latitude"),
                rs.getObject("longitude") == null ? null : rs.getDouble("longitude")
        ), params.toArray());
    }
}
