package com.social_navigator_ar.digest.integration.jdbc;

import com.social_navigator_ar.digest.integration.MainUserDirectory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Чтение отображаемого имени пользователя из users / provider_profiles (read-only).
 */
@Repository
public class JdbcMainUserDirectory implements MainUserDirectory {

    private final JdbcTemplate jdbcTemplate;

    public JdbcMainUserDirectory(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<String> displayName(Long userId) {
        String sql = """
                SELECT COALESCE(p.display_name, u.name) AS display_name
                FROM users u
                LEFT JOIN provider_profiles p ON p.user_id = u.id
                WHERE u.id = ?
                """;
        List<String> names = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("display_name"), userId);
        return names.stream().findFirst();
    }
}
