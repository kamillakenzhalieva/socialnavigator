package com.social_navigator_ar.digest.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Электронный билет для раздела «Мои билеты» и для участников организатора.
 */
public record TicketDto(
        Long id,
        String code,
        Long eventId,
        String eventTitle,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        String venueName,
        String venueAddress,
        Double venueLat,
        Double venueLon,
        String category,
        String categoryLabel,
        String categoryColor,
        String status,
        String statusLabel,
        String statusCssClass,
        BigDecimal price,
        LocalDateTime checkedInAt,
        LocalDateTime createdAt,
        String holderName
) {
}
