package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.domain.EventOrder;
import com.social_navigator_ar.digest.domain.Ticket;
import com.social_navigator_ar.digest.domain.enums.TicketStatus;
import com.social_navigator_ar.digest.repository.TicketRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Выдача и учёт электронных билетов.
 */
@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketCodeGenerator codeGenerator;
    private final CommissionCalculator calculator;

    public TicketService(TicketRepository ticketRepository,
                         TicketCodeGenerator codeGenerator,
                         CommissionCalculator calculator) {
        this.ticketRepository = ticketRepository;
        this.codeGenerator = codeGenerator;
        this.calculator = calculator;
    }

    /**
     * Выдаёт билеты по оплаченному заказу. Разбивка комиссии копируется в каждый билет,
     * остаток копеек уходит последнему билету, поэтому суммы по билетам равны сумме заказа.
     */
    public List<Ticket> issueTickets(EventOrder order) {
        List<TicketSplit> splits = calculator.splitPerTicket(order.getUnitPrice(), order.getQuantity());
        List<Ticket> tickets = new ArrayList<>(splits.size());
        for (TicketSplit split : splits) {
            Ticket ticket = new Ticket();
            ticket.setOrderId(order.getId());
            ticket.setEventId(order.getEventId());
            ticket.setUserId(order.getUserId());
            ticket.setCode(uniqueCode());
            ticket.setStatus(TicketStatus.ACTIVE);
            ticket.setPrice(split.price());
            ticket.setCommissionAmount(split.commission());
            ticket.setOrganizerAmount(split.organizer());
            tickets.add(ticket);
        }
        return ticketRepository.saveAll(tickets);
    }

    private String uniqueCode() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = codeGenerator.generate();
            if (ticketRepository.findByCode(code).isEmpty()) {
                return code;
            }
        }
        throw new IllegalStateException("Не удалось сгенерировать уникальный код билета");
    }
}
