package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.domain.Event;
import com.social_navigator_ar.digest.domain.Ticket;
import com.social_navigator_ar.digest.integration.MainUserDirectory;
import com.social_navigator_ar.digest.repository.EventRepository;
import com.social_navigator_ar.digest.repository.TicketRepository;
import com.social_navigator_ar.digest.web.dto.TicketDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Формирует представление билетов для «Моих билетов» и списка участников организатора.
 * Данные мероприятия берутся из снимка, поэтому билет не зависит от правок точки на карте.
 */
@Service
@Transactional(readOnly = true)
public class TicketViewService {

    private final TicketRepository ticketRepository;
    private final EventRepository eventRepository;
    private final MainUserDirectory userDirectory;

    public TicketViewService(TicketRepository ticketRepository,
                             EventRepository eventRepository,
                             MainUserDirectory userDirectory) {
        this.ticketRepository = ticketRepository;
        this.eventRepository = eventRepository;
        this.userDirectory = userDirectory;
    }

    public List<TicketDto> myTickets(Long userId) {
        return ticketRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toDto)
                .toList();
    }

    public List<TicketDto> eventTickets(Long eventId) {
        return ticketRepository.findByEventIdOrderByCreatedAtDesc(eventId).stream()
                .map(this::toDto)
                .toList();
    }

    public Optional<TicketDto> byCode(String code) {
        return ticketRepository.findByCode(code).map(this::toDto);
    }

    /** Билет по коду с проверкой доступа: владелец билета или организатор этого мероприятия. */
    @Transactional(readOnly = true)
    public TicketDto requireAccessible(String code, Long userId) {
        Ticket ticket = ticketRepository.findByCode(code)
                .orElseThrow(() -> new com.social_navigator_ar.digest.exception.NotFoundException(
                        "Билет не найден: " + code));
        Event event = eventRepository.findById(ticket.getEventId()).orElse(null);
        boolean owner = ticket.getUserId().equals(userId);
        boolean organizer = event != null && event.getOrganizerUserId().equals(userId);
        if (!owner && !organizer) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Билет недоступен для этого пользователя");
        }
        return toDto(ticket);
    }

    public TicketDto toDto(Ticket ticket) {
        Event event = eventRepository.findById(ticket.getEventId()).orElse(null);
        String holder = userDirectory.displayName(ticket.getUserId()).orElse(null);
        return new TicketDto(
                ticket.getId(),
                ticket.getCode(),
                ticket.getEventId(),
                event == null ? null : event.getTitle(),
                event == null ? null : event.getStartsAt(),
                event == null ? null : event.getEndsAt(),
                event == null ? null : event.getVenueName(),
                event == null ? null : event.getVenueAddress(),
                event == null ? null : event.getVenueLat(),
                event == null ? null : event.getVenueLon(),
                event == null ? null : event.getCategory().name(),
                event == null ? null : event.getCategory().getDisplayName(),
                event == null ? null : event.getCategory().getColor(),
                ticket.getStatus().name(),
                ticket.getStatus().getDisplayName(),
                ticket.getStatus().getCssClass(),
                ticket.getPrice(),
                ticket.getCheckedInAt(),
                ticket.getCreatedAt(),
                holder
        );
    }
}
