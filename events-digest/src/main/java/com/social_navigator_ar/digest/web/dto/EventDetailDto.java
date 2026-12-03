package com.social_navigator_ar.digest.web.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Полные данные события для страницы деталей и покупки.
 */
public record EventDetailDto(
        EventCardDto card,
        String description,
        LocalDateTime endsAt,
        List<TicketTypeDto> ticketTypes
) {
}
