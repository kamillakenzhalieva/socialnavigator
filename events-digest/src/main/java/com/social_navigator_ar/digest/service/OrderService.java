package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.config.DigestProperties;
import com.social_navigator_ar.digest.domain.Event;
import com.social_navigator_ar.digest.domain.EventOrder;
import com.social_navigator_ar.digest.domain.Payment;
import com.social_navigator_ar.digest.domain.Ticket;
import com.social_navigator_ar.digest.domain.TicketType;
import com.social_navigator_ar.digest.domain.enums.EventStatus;
import com.social_navigator_ar.digest.domain.enums.OrderStatus;
import com.social_navigator_ar.digest.domain.enums.PaymentStatus;
import com.social_navigator_ar.digest.exception.BusinessException;
import com.social_navigator_ar.digest.exception.NotFoundException;
import com.social_navigator_ar.digest.payment.PaymentProvider;
import com.social_navigator_ar.digest.payment.PaymentResult;
import com.social_navigator_ar.digest.repository.EventOrderRepository;
import com.social_navigator_ar.digest.repository.EventRepository;
import com.social_navigator_ar.digest.repository.PaymentRepository;
import com.social_navigator_ar.digest.repository.TicketRepository;
import com.social_navigator_ar.digest.repository.TicketTypeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Оформление и оплата заказов на билеты.
 * Места списываются атомарным UPDATE (защита от двойной продажи).
 * Платный заказ бронируется на holdMinutes, затем истекает и места возвращаются.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final EventRepository eventRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final EventOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final TicketRepository ticketRepository;
    private final CommissionCalculator calculator;
    private final TicketService ticketService;
    private final PaymentProvider paymentProvider;
    private final DigestProperties properties;

    public OrderService(EventRepository eventRepository,
                        TicketTypeRepository ticketTypeRepository,
                        EventOrderRepository orderRepository,
                        PaymentRepository paymentRepository,
                        TicketRepository ticketRepository,
                        CommissionCalculator calculator,
                        TicketService ticketService,
                        PaymentProvider paymentProvider,
                        DigestProperties properties) {
        this.eventRepository = eventRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.ticketRepository = ticketRepository;
        this.calculator = calculator;
        this.ticketService = ticketService;
        this.paymentProvider = paymentProvider;
        this.properties = properties;
    }

    @Transactional
    public OrderResult createOrder(Long userId, Long eventId, Long ticketTypeId, int quantity, String idempotencyKey) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = orderRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                EventOrder order = existing.get();
                return new OrderResult(order, ticketRepository.findByOrderId(order.getId()));
            }
        }

        LocalDateTime now = LocalDateTime.now();
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Мероприятие не найдено: " + eventId));
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new BusinessException("Мероприятие недоступно для покупки");
        }
        TicketType ticketType = ticketTypeRepository.findById(ticketTypeId)
                .orElseThrow(() -> new NotFoundException("Тип билета не найден: " + ticketTypeId));
        if (!ticketType.getEvent().getId().equals(eventId)) {
            throw new BusinessException("Тип билета не относится к этому мероприятию");
        }
        if (quantity < 1) {
            throw new BusinessException("Укажите количество билетов");
        }
        if (ticketType.getMaxPerOrder() != null && quantity > ticketType.getMaxPerOrder()) {
            throw new BusinessException("За один заказ можно купить не больше "
                    + ticketType.getMaxPerOrder() + " билетов");
        }

        int reserved = ticketTypeRepository.reserve(ticketType.getId(), quantity, now);
        if (reserved == 0) {
            throw new BusinessException("Недостаточно свободных мест или продажи закрыты");
        }

        CommissionResult split = calculator.split(ticketType.getPrice(), quantity);
        EventOrder order = new EventOrder();
        order.setUserId(userId);
        order.setEventId(eventId);
        order.setTicketTypeId(ticketType.getId());
        order.setQuantity(quantity);
        order.setUnitPrice(ticketType.getPrice());
        order.setTotalAmount(split.total());
        order.setCommissionRate(calculator.rate());
        order.setCommissionAmount(split.commission());
        order.setOrganizerAmount(split.organizer());
        order.setIdempotencyKey(idempotencyKey);

        boolean free = split.total().signum() == 0;
        order.setStatus(free ? OrderStatus.FREE : OrderStatus.PENDING_PAYMENT);
        order.setExpiresAt(free ? null : now.plusMinutes(properties.getOrder().getHoldMinutes()));
        order = orderRepository.save(order);

        if (free) {
            order.setPaidAt(now);
            List<Ticket> tickets = ticketService.issueTickets(order);
            return new OrderResult(order, tickets);
        }
        return new OrderResult(order, List.of());
    }

    @Transactional
    public OrderResult payOrder(Long orderId, Long userId) {
        EventOrder order = loadOwnOrder(orderId, userId);
        if (order.getStatus() == OrderStatus.PAID) {
            return new OrderResult(order, ticketRepository.findByOrderId(order.getId()));
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("Заказ нельзя оплатить: " + order.getStatus().getDisplayName());
        }

        LocalDateTime now = LocalDateTime.now();
        if (order.isExpired(now)) {
            releaseSeats(order);
            order.setStatus(OrderStatus.EXPIRED);
            orderRepository.save(order);
            throw new BusinessException("Время брони истекло, оформите заказ заново");
        }

        PaymentResult result = paymentProvider.charge(order);
        Payment payment = new Payment();
        payment.setOrderId(order.getId());
        payment.setProvider(paymentProvider.name());
        payment.setExternalId(result.externalId());
        payment.setAmount(order.getTotalAmount());
        payment.setRawPayload(result.rawPayload());
        payment.setStatus(PaymentStatus.INITIATED);
        payment = paymentRepository.save(payment);

        if (!result.isSucceeded()) {
            payment.setStatus(PaymentStatus.FAILED);
            paymentRepository.save(payment);
            releaseSeats(order);
            order.setStatus(OrderStatus.FAILED);
            orderRepository.save(order);
            throw new BusinessException("Оплата не прошла, попробуйте ещё раз");
        }

        payment.setStatus(PaymentStatus.SUCCEEDED);
        paymentRepository.save(payment);
        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(now);
        order.setExpiresAt(null);
        orderRepository.save(order);

        List<Ticket> tickets = ticketService.issueTickets(order);
        return new OrderResult(order, tickets);
    }

    /** Планировщик: возвращает места по истёкшим броням. */
    @Transactional
    public void expireHolds() {
        List<EventOrder> expired = orderRepository.findByStatusAndExpiresAtBefore(
                OrderStatus.PENDING_PAYMENT, LocalDateTime.now());
        for (EventOrder order : expired) {
            releaseSeats(order);
            order.setStatus(OrderStatus.EXPIRED);
            orderRepository.save(order);
        }
        if (!expired.isEmpty()) {
            log.info("Истекло броней: {}", expired.size());
        }
    }

    private void releaseSeats(EventOrder order) {
        ticketTypeRepository.release(order.getTicketTypeId(), order.getQuantity());
    }

    public EventOrder loadOwnOrder(Long orderId, Long userId) {
        EventOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Заказ не найден: " + orderId));
        if (!order.getUserId().equals(userId)) {
            throw new AccessDeniedException("Заказ принадлежит другому пользователю");
        }
        return order;
    }

    /** Заказ с билетами для отображения владельцу. */
    public OrderResult getOwnOrder(Long orderId, Long userId) {
        EventOrder order = loadOwnOrder(orderId, userId);
        return new OrderResult(order, ticketRepository.findByOrderId(order.getId()));
    }
}
