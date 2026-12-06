package com.social_navigator_ar.digest.web.dto;

import java.util.List;

/**
 * Страница результатов витрины.
 */
public record PagedEventsDto(
        List<EventCardDto> items,
        long total,
        int page,
        int size,
        int totalPages
) {
}
