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
import com.social_navigator_ar.digest.payment.PaymentProvider;
import com.social_navigator_ar.digest.payment.PaymentResult;
import com.social_navigator_ar.digest.repository.EventOrderRepository;
import com.social_navigator_ar.digest.repository.EventRepository;
import com.social_navigator_ar.digest.repository.PaymentRepository;
import com.social_navigator_ar.digest.repository.TicketRepository;
import com.social_navigator_ar.digest.repository.TicketTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderServiceTest {

    private static final Long USER_ID = 7L;
    private static final Long EVENT_ID = 10L;
    private static final Long TYPE_ID = 100L;

    private EventRepository eventRepository;
    private TicketTypeRepository ticketTypeRepository;
    private EventOrderRepository orderRepository;
    private PaymentRepository paymentRepository;
    private TicketRepository ticketRepository;
    private TicketService ticketService;
    private PaymentProvider paymentProvider;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        eventRepository = mock(EventRepository.class);
        ticketTypeRepository = mock(TicketTypeRepository.class);
        orderRepository = mock(EventOrderRepository.class);
        paymentRepository = mock(PaymentRepository.class);
        ticketRepository = mock(TicketRepository.class);
        ticketService = mock(TicketService.class);
        paymentProvider = mock(PaymentProvider.class);

        DigestProperties properties = new DigestProperties();
        CommissionCalculator calculator = new CommissionCalculator(properties);

        when(orderRepository.save(any(EventOrder.class))).thenAnswer(invocation -> {
            EventOrder order = invocation.getArgument(0);
            if (order.getId() == null) {
                order.setId(555L);
            }
            return order;
        });
        when(paymentRepository.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        orderService = new OrderService(eventRepository, ticketTypeRepository, orderRepository,
                paymentRepository, ticketRepository, calculator, ticketService, paymentProvider, properties);
    }

    private Event publishedEvent() {
        Event event = new Event();
        event.setId(EVENT_ID);
        event.setStatus(EventStatus.PUBLISHED);
        return event;
    }

    private TicketType ticketType(String price, int capacity) {
        TicketType type = new TicketType();
        type.setId(TYPE_ID);
        type.setName("Входной");
        type.setPrice(new BigDecimal(price));
        type.setCapacity(capacity);
        type.setSold(0);
        type.setMaxPerOrder(5);
        type.setEvent(publishedEvent());
        return type;
    }

    @Test
    void paidOrderHoldsSeatsAndStoresThreePercentSplit() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(publishedEvent()));
        when(ticketTypeRepository.findById(TYPE_ID)).thenReturn(Optional.of(ticketType("150.00", 10)));
        when(ticketTypeRepository.reserve(eq(TYPE_ID), eq(2), any())).thenReturn(1);

        OrderResult result = orderService.createOrder(USER_ID, EVENT_ID, TYPE_ID, 2, "key-1");

        assertThat(result.order().getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(result.order().getTotalAmount()).isEqualByComparingTo("300.00");
        assertThat(result.order().getCommissionAmount()).isEqualByComparingTo("9.00");
        assertThat(result.order().getOrganizerAmount()).isEqualByComparingTo("291.00");
        assertThat(result.order().getCommissionRate()).isEqualByComparingTo("0.03");
        assertThat(result.order().getExpiresAt()).isNotNull();
        assertThat(result.tickets()).isEmpty();
    }

    @Test
    void freeOrderIssuesTicketsImmediately() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(publishedEvent()));
        when(ticketTypeRepository.findById(TYPE_ID)).thenReturn(Optional.of(ticketType("0.00", 10)));
        when(ticketTypeRepository.reserve(eq(TYPE_ID), eq(3), any())).thenReturn(1);
        when(ticketService.issueTickets(any(EventOrder.class)))
                .thenReturn(List.of(new Ticket(), new Ticket(), new Ticket()));

        OrderResult result = orderService.createOrder(USER_ID, EVENT_ID, TYPE_ID, 3, null);

        assertThat(result.order().getStatus()).isEqualTo(OrderStatus.FREE);
        assertThat(result.order().getTotalAmount()).isEqualByComparingTo("0.00");
        assertThat(result.order().getCommissionAmount()).isEqualByComparingTo("0.00");
        assertThat(result.order().getExpiresAt()).isNull();
        assertThat(result.order().getPaidAt()).isNotNull();
        assertThat(result.tickets()).hasSize(3);
    }

    @Test
    void rejectsOrderWhenNoSeatsAvailable() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(publishedEvent()));
        when(ticketTypeRepository.findById(TYPE_ID)).thenReturn(Optional.of(ticketType("150.00", 1)));
        when(ticketTypeRepository.reserve(eq(TYPE_ID), eq(2), any())).thenReturn(0);

        assertThatThrownBy(() -> orderService.createOrder(USER_ID, EVENT_ID, TYPE_ID, 2, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Недостаточно свободных мест");
    }

    @Test
    void rejectsQuantityAbovePerOrderLimit() {
        when(eventRepository.findById(EVENT_ID)).thenReturn(Optional.of(publishedEvent()));
        when(ticketTypeRepository.findById(TYPE_ID)).thenReturn(Optional.of(ticketType("150.00", 50)));

        assertThatThrownBy(() -> orderService.createOrder(USER_ID, EVENT_ID, TYPE_ID, 9, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("не больше 5");
    }

    @Test
    void repeatedIdempotencyKeyReturnsSameOrder() {
        EventOrder existing = new EventOrder();
        existing.setId(777L);
        existing.setQuantity(2);
        when(orderRepository.findByIdempotencyKey("key-dup")).thenReturn(Optional.of(existing));
        when(ticketRepository.findByOrderId(777L)).thenReturn(List.of(new Ticket()));

        OrderResult result = orderService.createOrder(USER_ID, EVENT_ID, TYPE_ID, 2, "key-dup");

        assertThat(result.order().getId()).isEqualTo(777L);
        assertThat(result.tickets()).hasSize(1);
    }

    @Test
    void payOrderMarksPaidAndIssuesTickets() {
        EventOrder order = new EventOrder();
        order.setId(555L);
        order.setUserId(USER_ID);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setTotalAmount(new BigDecimal("300.00"));
        order.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        when(orderRepository.findById(555L)).thenReturn(Optional.of(order));
        when(paymentProvider.name()).thenReturn("demo");
        when(paymentProvider.charge(order)).thenReturn(
                new PaymentResult(PaymentResult.PaymentOutcome.SUCCEEDED, "DEMO-1", "{}"));
        when(ticketService.issueTickets(order)).thenReturn(List.of(new Ticket(), new Ticket()));

        OrderResult result = orderService.payOrder(555L, USER_ID);

        assertThat(result.order().getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(result.order().getPaidAt()).isNotNull();
        assertThat(result.tickets()).hasSize(2);
        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository, atLeastOnce()).save(captor.capture());
        assertThat(captor.getValue().getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(captor.getValue().getProvider()).isEqualTo("demo");
    }

    @Test
    void cannotPayAnotherUsersOrder() {
        EventOrder order = new EventOrder();
        order.setId(555L);
        order.setUserId(999L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        when(orderRepository.findById(555L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.payOrder(555L, USER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void expireHoldsReleasesSeats() {
        EventOrder order = new EventOrder();
        order.setId(900L);
        order.setTicketTypeId(TYPE_ID);
        order.setQuantity(2);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        when(orderRepository.findByStatusAndExpiresAtBefore(eq(OrderStatus.PENDING_PAYMENT), any()))
                .thenReturn(List.of(order));

        orderService.expireHolds();

        assertThat(order.getStatus()).isEqualTo(OrderStatus.EXPIRED);
        verify(ticketTypeRepository).release(TYPE_ID, 2);
    }
}
