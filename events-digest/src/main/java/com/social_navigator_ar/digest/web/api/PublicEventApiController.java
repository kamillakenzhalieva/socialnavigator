package com.social_navigator_ar.digest.web.api;

import com.social_navigator_ar.digest.domain.enums.EventCategory;
import com.social_navigator_ar.digest.service.CatalogService;
import com.social_navigator_ar.digest.web.dto.CategoryDto;
import com.social_navigator_ar.digest.web.dto.EventDetailDto;
import com.social_navigator_ar.digest.web.dto.PagedEventsDto;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Публичный JSON API каталога мероприятий.
 */
@RestController
@RequestMapping("/api/digest")
public class PublicEventApiController {

    private final CatalogService catalogService;

    public PublicEventApiController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return catalogService.categories();
    }

    @GetMapping("/events")
    public PagedEventsDto list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false, defaultValue = "false") boolean free,
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "0") int page,
            @RequestParam(required = false, defaultValue = "12") int size) {
        EventCategory categoryEnum = parseCategory(category);
        LocalDateTime fromDateTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toDateTime = to == null ? null : to.atTime(LocalTime.MAX);
        return catalogService.search(categoryEnum, fromDateTime, toDateTime, free, q, page, size);
    }

    @GetMapping("/events/{id}")
    public EventDetailDto detail(@PathVariable Long id) {
        return catalogService.getDetail(id);
    }

    private EventCategory parseCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        try {
            return EventCategory.valueOf(category.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
