package com.social_navigator_ar.digest.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Тип билета для витрины и страницы покупки.
 */
public record TicketTypeDto(
        Long id,
        String name,
        BigDecimal price,
        boolean free,
        int capacity,
        int sold,
        int remaining,
        Integer maxPerOrder,
        LocalDateTime saleStart,
        LocalDateTime saleEnd,
        boolean saleOpen
) {
}
