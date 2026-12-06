package com.social_navigator_ar.digest.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Карточка события для сетки дайджеста.
 */
public record EventCardDto(
        Long id,
        String title,
        String category,
        String categoryLabel,
        String categoryColor,
        LocalDateTime startsAt,
        String venueName,
        String venueAddress,
        Double venueLat,
        Double venueLon,
        Long markerId,
        BigDecimal minPrice,
        boolean free,
        int remaining,
        int capacity,
        String organizerName,
        String coverUrl,
        String status,
        String statusLabel,
        String statusCssClass,
        boolean priorityActive
) {
}
