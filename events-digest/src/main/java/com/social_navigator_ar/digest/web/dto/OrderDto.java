package com.social_navigator_ar.digest.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Результат оформления/оплаты заказа для страницы покупки.
 */
public record OrderDto(
        Long id,
        Long eventId,
        String eventTitle,
        LocalDateTime startsAt,
        String venueName,
        String venueAddress,
        int quantity,
        BigDecimal total,
        BigDecimal commission,
        BigDecimal organizerAmount,
        String status,
        String statusLabel,
        String statusCssClass,
        LocalDateTime expiresAt,
        LocalDateTime paidAt,
        List<TicketDto> tickets
) {
}
