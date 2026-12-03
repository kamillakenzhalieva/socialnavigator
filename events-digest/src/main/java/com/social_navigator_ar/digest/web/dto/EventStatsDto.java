package com.social_navigator_ar.digest.web.dto;

import java.math.BigDecimal;

/**
 * Итоговая статистика по мероприятию с учётом комиссии 3%.
 */
public record EventStatsDto(
        Long eventId,
        int capacity,
        int sold,
        int remaining,
        int ticketsIssued,
        int ticketsCheckedIn,
        BigDecimal revenue,
        BigDecimal commission,
        BigDecimal organizerAmount
) {
}
