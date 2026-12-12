package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.domain.Event;
import com.social_navigator_ar.digest.domain.TicketType;
import com.social_navigator_ar.digest.domain.enums.EventCategory;
import com.social_navigator_ar.digest.domain.enums.EventStatus;
import com.social_navigator_ar.digest.exception.NotFoundException;
import com.social_navigator_ar.digest.repository.EventRepository;
import com.social_navigator_ar.digest.web.dto.CategoryDto;
import com.social_navigator_ar.digest.web.dto.EventCardDto;
import com.social_navigator_ar.digest.web.dto.EventDetailDto;
import com.social_navigator_ar.digest.web.dto.PagedEventsDto;
import com.social_navigator_ar.digest.web.dto.TicketTypeDto;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Чтение каталога мероприятий: витрина, карточка, детали.
 */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final EventRepository eventRepository;

    public CatalogService(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    public List<CategoryDto> categories() {
        return java.util.Arrays.stream(EventCategory.values())
                .map(c -> new CategoryDto(c.name(), c.getDisplayName(), c.getColor()))
                .toList();
    }

    public PagedEventsDto search(EventCategory category, LocalDateTime from, LocalDateTime to,
                                 boolean freeOnly, String query, int page, int size) {
        List<Event> events = eventRepository.findAll(
                buildSearchSpecification(category, from, to, freeOnly, query),
                Sort.by(Sort.Direction.ASC, "startsAt"));

<<<<<<< Updated upstream
=======
        var active = priorities.active();
        events = new java.util.ArrayList<>(events);
        events.sort(Comparator.comparing((Event e) -> active.matches(
                        e.getProviderProfileId(), e.getOrganizerUserId(), e.getMarkerId())).reversed()
                .thenComparing(Event::getStartsAt).thenComparing(Event::getId));
>>>>>>> Stashed changes
        int safeSize = Math.max(size, 1);
        int total = events.size();
        int totalPages = (int) Math.ceil((double) total / safeSize);
        int safePage = Math.max(page, 0);
        int fromIndex = Math.min(safePage * safeSize, total);
        int toIndex = Math.min(fromIndex + safeSize, total);

        List<EventCardDto> items = events.subList(fromIndex, toIndex).stream()
<<<<<<< Updated upstream
                .map(this::toCard)
=======
                .map(e -> toCard(e, active.matches(e.getProviderProfileId(), e.getOrganizerUserId(), e.getMarkerId())))
>>>>>>> Stashed changes
                .toList();
        return new PagedEventsDto(items, total, safePage, safeSize, totalPages);
    }

    /**
     * Фильтры витрины собираются через Criteria API: условия добавляются только когда нужны.
     * Это надёжнее JPQL с nullable-параметрами («? is null» на PostgreSQL не типизируется).
     */
    private Specification<Event> buildSearchSpecification(EventCategory category, LocalDateTime from,
                                                          LocalDateTime to, boolean freeOnly, String query) {
        Specification<Event> spec = (root, cq, cb) -> cb.equal(root.get("status"), EventStatus.PUBLISHED);

        if (category != null) {
            spec = spec.and((root, cq, cb) -> cb.equal(root.get("category"), category));
        }
        if (from != null) {
            spec = spec.and((root, cq, cb) -> cb.greaterThanOrEqualTo(root.get("startsAt"), from));
        }
        if (to != null) {
            spec = spec.and((root, cq, cb) -> cb.lessThanOrEqualTo(root.get("startsAt"), to));
        }
        if (query != null && !query.isBlank()) {
            String like = "%" + query.trim().toLowerCase() + "%";
            spec = spec.and((root, cq, cb) -> cb.or(
                    cb.like(cb.lower(root.get("title")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("venueName"), "")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("venueAddress"), "")), like)));
        }
        if (freeOnly) {
            spec = spec.and((root, cq, cb) -> {
                var subquery = cq.subquery(Long.class);
                var ticketType = subquery.from(TicketType.class);
                subquery.select(cb.literal(1L))
                        .where(cb.equal(ticketType.get("event"), root),
                               cb.equal(ticketType.get("price"), BigDecimal.ZERO));
                return cb.exists(subquery);
            });
        }
        return spec;
    }

    public EventDetailDto getDetail(Long id) {
        Event event = eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Мероприятие не найдено: " + id));
        List<TicketTypeDto> ticketTypes = event.getTicketTypes().stream()
                .sorted(Comparator.comparing(TicketType::getId))
                .map(this::toTicketType)
                .toList();
        return new EventDetailDto(toCard(event), event.getDescription(), event.getEndsAt(), ticketTypes);
    }

    public Event requireEvent(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Мероприятие не найдено: " + id));
    }

    public EventCardDto toCard(Event event) {
<<<<<<< Updated upstream
        LocalDateTime now = LocalDateTime.now();
=======
        var active = priorities.active();
        return toCard(event, active.matches(event.getProviderProfileId(), event.getOrganizerUserId(), event.getMarkerId()));
    }

    private EventCardDto toCard(Event event, boolean priorityActive) {
>>>>>>> Stashed changes
        int remaining = event.totalRemaining();
        int capacity = event.totalCapacity();
        boolean free = event.getTicketTypes().stream().anyMatch(TicketType::isFree);
        return new EventCardDto(
                event.getId(),
                event.getTitle(),
                event.getCategory().name(),
                event.getCategory().getDisplayName(),
                event.getCategory().getColor(),
                event.getStartsAt(),
                event.getVenueName(),
                event.getVenueAddress(),
                event.getVenueLat(),
                event.getVenueLon(),
                event.getMarkerId(),
                event.minPrice(),
                free,
                remaining,
                capacity,
                event.getOrganizerName(),
                event.getCoverUrl(),
                event.getStatus().name(),
                event.getStatus().getDisplayName(),
                event.getStatus().getCssClass()
        );
    }

    public TicketTypeDto toTicketType(TicketType ticketType) {
        return new TicketTypeDto(
                ticketType.getId(),
                ticketType.getName(),
                ticketType.getPrice(),
                ticketType.isFree(),
                ticketType.getCapacity(),
                ticketType.getSold(),
                ticketType.remaining(),
                ticketType.getMaxPerOrder(),
                ticketType.getSaleStart(),
                ticketType.getSaleEnd(),
                ticketType.isSaleOpen(LocalDateTime.now())
        );
    }
}
