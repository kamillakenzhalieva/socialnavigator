package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.domain.Event;
import com.social_navigator_ar.digest.domain.EventOrder;
import com.social_navigator_ar.digest.domain.Ticket;
import com.social_navigator_ar.digest.domain.TicketType;
import com.social_navigator_ar.digest.domain.enums.EventCategory;
import com.social_navigator_ar.digest.domain.enums.EventStatus;
import com.social_navigator_ar.digest.domain.enums.OrderStatus;
import com.social_navigator_ar.digest.domain.enums.TicketStatus;
import com.social_navigator_ar.digest.exception.BusinessException;
import com.social_navigator_ar.digest.exception.NotFoundException;
import com.social_navigator_ar.digest.integration.DigestUser;
import com.social_navigator_ar.digest.integration.MarkerDirectory;
import com.social_navigator_ar.digest.integration.MarkerInfo;
import com.social_navigator_ar.digest.repository.EventOrderRepository;
import com.social_navigator_ar.digest.repository.EventRepository;
import com.social_navigator_ar.digest.repository.TicketRepository;
import com.social_navigator_ar.digest.repository.TicketTypeRepository;
import com.social_navigator_ar.digest.web.dto.EventStatsDto;
import com.social_navigator_ar.digest.web.dto.OrganizerEventDto;
import com.social_navigator_ar.digest.web.dto.OrganizerEventForm;
import com.social_navigator_ar.digest.web.dto.TicketDto;
import com.social_navigator_ar.digest.web.dto.TicketTypeDto;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Логика организатора: создание и ведение мероприятий, статистика продаж и комиссии,
 * отметка прихода участников. Каждый метод проверяет, что событие принадлежит организатору.
 */
@Service
public class OrganizerService {

    private final EventRepository eventRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final EventOrderRepository orderRepository;
    private final TicketRepository ticketRepository;
    private final MarkerDirectory markerDirectory;
    private final CatalogService catalogService;
    private final TicketViewService ticketViewService;

    public OrganizerService(EventRepository eventRepository,
                            TicketTypeRepository ticketTypeRepository,
                            EventOrderRepository orderRepository,
                            TicketRepository ticketRepository,
                            MarkerDirectory markerDirectory,
                            CatalogService catalogService,
                            TicketViewService ticketViewService) {
        this.eventRepository = eventRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.orderRepository = orderRepository;
        this.ticketRepository = ticketRepository;
        this.markerDirectory = markerDirectory;
        this.catalogService = catalogService;
        this.ticketViewService = ticketViewService;
    }

    public void requireProvider(DigestUser user) {
        if (!user.isVerifiedProvider()) {
            throw new AccessDeniedException("Создавать мероприятия может только верифицированный поставщик услуг");
        }
    }

    @Transactional
    public Event createEvent(DigestUser user, OrganizerEventForm form) {
        requireProvider(user);
        Event event = new Event();
        event.setOrganizerUserId(user.userId());
        event.setProviderProfileId(user.providerId());
        event.setOrganizerName(user.organizerDisplayName());
        event.setStatus(EventStatus.DRAFT);
        applyEventFields(event, form);
        addTicketTypeTo(event, form);

        Event saved = eventRepository.save(event);
        saved.getTicketTypes().size();
        return saved;
    }

    @Transactional
    public Event updateEvent(DigestUser user, Long eventId, OrganizerEventForm form) {
        requireProvider(user);
        Event event = loadOwnEvent(user, eventId);
        applyEventFields(event, form);

        if (event.getTicketTypes().size() == 1) {
            TicketType only = event.getTicketTypes().get(0);
            if (only.getSold() == null || only.getSold() == 0) {
                applyTicketFields(only, form);
            }
        }
        return eventRepository.save(event);
    }

    @Transactional
    public Event addTicketType(DigestUser user, Long eventId, OrganizerEventForm form) {
        requireProvider(user);
        Event event = loadOwnEvent(user, eventId);
        addTicketTypeTo(event, form);
        return eventRepository.save(event);
    }

    @Transactional
    public Event publishEvent(DigestUser user, Long eventId) {
        requireProvider(user);
        Event event = loadOwnEvent(user, eventId);
        if (event.getTicketTypes().isEmpty()) {
            throw new BusinessException("Добавьте хотя бы один тип билета");
        }
        validateSaleWindow(event);
        event.setStatus(EventStatus.PUBLISHED);
        return eventRepository.save(event);
    }

    @Transactional
    public Event cancelEvent(DigestUser user, Long eventId) {
        requireProvider(user);
        Event event = loadOwnEvent(user, eventId);
        event.setStatus(EventStatus.CANCELLED);
        return eventRepository.save(event);
    }

    private void validateSaleWindow(Event event) {
        LocalDateTime now = LocalDateTime.now();
        boolean anyOpen = event.getTicketTypes().stream().anyMatch(t -> t.isSaleOpen(now));
        if (!anyOpen) {
            throw new BusinessException("Период продаж билетов уже закрыт — проверьте даты продаж");
        }
    }

    @Transactional(readOnly = true)
    public List<OrganizerEventDto> myEvents(DigestUser user) {
        requireProvider(user);
        return eventRepository.findByOrganizerUserIdOrderByStartsAtDesc(user.userId()).stream()
                .map(this::toOrganizerDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public EventStatsDto stats(DigestUser user, Long eventId) {
        requireProvider(user);
        return computeStats(loadOwnEvent(user, eventId));
    }

    @Transactional(readOnly = true)
    public List<TicketDto> participants(DigestUser user, Long eventId) {
        requireProvider(user);
        loadOwnEvent(user, eventId);
        return ticketViewService.eventTickets(eventId);
    }

    /** Отметка прихода по коду билета (сканирование QR организатором). */
    @Transactional
    public TicketDto checkIn(DigestUser user, String code) {
        requireProvider(user);
        Ticket ticket = ticketRepository.findByCode(code)
                .orElseThrow(() -> new NotFoundException("Билет не найден: " + code));
        Event event = eventRepository.findById(ticket.getEventId())
                .orElseThrow(() -> new NotFoundException("Мероприятие билета не найдено"));
        if (!event.getOrganizerUserId().equals(user.userId())) {
            throw new AccessDeniedException("Билет относится к чужому мероприятию");
        }
        if (ticket.getStatus() == TicketStatus.USED) {
            throw new BusinessException("Билет уже использован");
        }
        if (ticket.getStatus() != TicketStatus.ACTIVE) {
            throw new BusinessException("Билет недействителен: " + ticket.getStatus().getDisplayName());
        }
        ticket.setStatus(TicketStatus.USED);
        ticket.setCheckedInAt(LocalDateTime.now());
        ticket.setCheckedInBy(user.userId());
        ticketRepository.save(ticket);
        return ticketViewService.toDto(ticket);
    }

    private OrganizerEventDto toOrganizerDto(Event event) {
        EventStatsDto stats = computeStats(event);
        List<TicketTypeDto> types = event.getTicketTypes().stream()
                .map(catalogService::toTicketType)
                .toList();
        return new OrganizerEventDto(
                event.getId(),
                event.getTitle(),
                event.getCategory().getDisplayName(),
                event.getCategory().getColor(),
                event.getStartsAt(),
                event.getStatus().name(),
                event.getStatus().getDisplayName(),
                event.getStatus().getCssClass(),
                stats.capacity(),
                stats.sold(),
                stats.remaining(),
                stats.ticketsCheckedIn(),
                stats.revenue(),
                stats.commission(),
                stats.organizerAmount(),
                types
        );
    }

    /** Итоги считаются суммированием сохранённых в заказах значений, без пересчёта комиссии. */
    private EventStatsDto computeStats(Event event) {
        List<EventOrder> paid = new ArrayList<>();
        paid.addAll(orderRepository.findByEventIdAndStatus(event.getId(), OrderStatus.PAID));
        paid.addAll(orderRepository.findByEventIdAndStatus(event.getId(), OrderStatus.FREE));

        BigDecimal revenue = sum(paid, EventOrder::getTotalAmount);
        BigDecimal commission = sum(paid, EventOrder::getCommissionAmount);
        BigDecimal organizer = sum(paid, EventOrder::getOrganizerAmount);

        int capacity = event.totalCapacity();
        int remaining = event.totalRemaining();
        int issued = ticketRepository.findByEventIdOrderByCreatedAtDesc(event.getId()).size();
        int checkedIn = (int) ticketRepository.countByEventIdAndStatus(event.getId(), TicketStatus.USED);

        return new EventStatsDto(event.getId(), capacity, capacity - remaining, remaining,
                issued, checkedIn, revenue, commission, organizer);
    }

    private BigDecimal sum(List<EventOrder> orders, java.util.function.Function<EventOrder, BigDecimal> getter) {
        return orders.stream()
                .map(getter)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Event loadOwnEvent(DigestUser user, Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Мероприятие не найдено: " + eventId));
        if (!event.getOrganizerUserId().equals(user.userId())) {
            throw new AccessDeniedException("Мероприятие принадлежит другому организатору");
        }
        return event;
    }

    private EventCategory parseCategory(String category) {
        if (category == null || category.isBlank()) {
            return EventCategory.OTHER;
        }
        try {
            return EventCategory.valueOf(category.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return EventCategory.OTHER;
        }
    }

    private void applyEventFields(Event event, OrganizerEventForm form) {
        event.setTitle(form.getTitle() == null ? "Без названия" : form.getTitle().trim());
        event.setDescription(form.getDescription());
        event.setCategory(parseCategory(form.getCategory()));
        event.setStartsAt(form.getStartsAt());
        event.setEndsAt(form.getEndsAt());
        event.setCoverUrl(form.getCoverUrl());
        resolveVenue(event, form);
    }

    /** Площадка: выбранная точка на карте (снимок) или введённый вручную адрес. */
    private void resolveVenue(Event event, OrganizerEventForm form) {
        if (form.getMarkerId() != null) {
            MarkerInfo marker = markerDirectory.findById(form.getMarkerId()).orElse(null);
            if (marker != null) {
                event.setMarkerId(marker.id());
                event.setVenueName(marker.name());
                event.setVenueAddress(marker.address());
                event.setVenueLat(marker.latitude());
                event.setVenueLon(marker.longitude());
                return;
            }
        }
        event.setMarkerId(null);
        event.setVenueName(form.getVenueName());
        event.setVenueAddress(form.getVenueAddress());
        event.setVenueLat(form.getVenueLat());
        event.setVenueLon(form.getVenueLon());
    }

    private void addTicketTypeTo(Event event, OrganizerEventForm form) {
        TicketType ticketType = new TicketType();
        applyTicketFields(ticketType, form);
        event.addTicketType(ticketType);
    }

    private void applyTicketFields(TicketType ticketType, OrganizerEventForm form) {
        String name = form.getTicketName();
        ticketType.setName(name == null || name.isBlank() ? "Входной билет" : name.trim());
        ticketType.setPrice(form.getPrice() == null
                ? BigDecimal.ZERO
                : form.getPrice().setScale(2, RoundingMode.HALF_UP));
        ticketType.setCapacity(form.getCapacity() == null ? 1 : form.getCapacity());
        ticketType.setMaxPerOrder(form.getMaxPerOrder() == null ? 1 : form.getMaxPerOrder());
        ticketType.setSaleStart(form.getSaleStart());
        ticketType.setSaleEnd(form.getSaleEnd());
        if (ticketType.getSold() == null) {
            ticketType.setSold(0);
        }
    }

    /** DTO мероприятия организатора с проверкой владения. */
    @Transactional(readOnly = true)
    public OrganizerEventDto toDto(DigestUser user, Long eventId) {
        requireProvider(user);
        return toOrganizerDto(loadOwnEvent(user, eventId));
    }
}
