package com.social_navigator_ar.admin.provider;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Счётчики анкет поставщиков услуг (таблица provider_profiles основного сервиса, только чтение).
 * Сами решения (одобрить / отклонить) принимаются через REST API верификации основного сервиса:
 * /api/admin/verifications — см. страницу «Модерация».
 */
@Component
public class ProviderStats {

    private final JdbcTemplate jdbc;

    public ProviderStats(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** type: ORGANIZATION / SPECIALIST; status: PENDING / VERIFIED / REJECTED. */
    public long count(String type, String status) {
        Long n = jdbc.queryForObject(
                "SELECT count(*) FROM public.provider_profiles WHERE type = ? AND verification_status = ?",
                Long.class, type, status);
        return n == null ? 0 : n;
    }
}
