package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.domain.Event;
import com.social_navigator_ar.digest.domain.EventOrder;
import com.social_navigator_ar.digest.domain.Ticket;
import com.social_navigator_ar.digest.repository.EventRepository;
import com.social_navigator_ar.digest.web.dto.OrderDto;
import com.social_navigator_ar.digest.web.dto.TicketDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Преобразует заказ и его билеты в DTO для страницы покупки и API.
 */
@Service
@Transactional(readOnly = true)
public class OrderViewService {

    private final EventRepository eventRepository;
    private final TicketViewService ticketViewService;

    public OrderViewService(EventRepository eventRepository, TicketViewService ticketViewService) {
        this.eventRepository = eventRepository;
        this.ticketViewService = ticketViewService;
    }

    public OrderDto toDto(EventOrder order, List<Ticket> tickets) {
        Event event = eventRepository.findById(order.getEventId()).orElse(null);
        List<TicketDto> ticketDtos = tickets.stream().map(ticketViewService::toDto).toList();
        return new OrderDto(
                order.getId(),
                order.getEventId(),
                event == null ? null : event.getTitle(),
                event == null ? null : event.getStartsAt(),
                event == null ? null : event.getVenueName(),
                event == null ? null : event.getVenueAddress(),
                order.getQuantity(),
                order.getTotalAmount(),
                order.getCommissionAmount(),
                order.getOrganizerAmount(),
                order.getStatus().name(),
                order.getStatus().getDisplayName(),
                order.getStatus().getCssClass(),
                order.getExpiresAt(),
                order.getPaidAt(),
                ticketDtos
        );
    }
}
