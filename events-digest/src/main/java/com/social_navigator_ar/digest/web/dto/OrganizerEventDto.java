package com.social_navigator_ar.digest.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Строка списка «Мои мероприятия» со сводкой продаж и комиссии.
 */
public record OrganizerEventDto(
        Long id,
        String title,
        String categoryLabel,
        String categoryColor,
        LocalDateTime startsAt,
        String status,
        String statusLabel,
        String statusCssClass,
        int capacity,
        int sold,
        int remaining,
        int ticketsCheckedIn,
        BigDecimal revenue,
        BigDecimal commission,
        BigDecimal organizerAmount,
        List<TicketTypeDto> ticketTypes
) {
}
