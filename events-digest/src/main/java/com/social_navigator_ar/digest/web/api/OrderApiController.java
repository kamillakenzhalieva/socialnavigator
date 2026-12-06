package com.social_navigator_ar.digest.web.api;

import com.social_navigator_ar.digest.integration.CurrentUserProvider;
import com.social_navigator_ar.digest.integration.DigestUser;
import com.social_navigator_ar.digest.service.OrderResult;
import com.social_navigator_ar.digest.service.OrderService;
import com.social_navigator_ar.digest.service.OrderViewService;
import com.social_navigator_ar.digest.web.dto.CreateOrderRequest;
import com.social_navigator_ar.digest.web.dto.OrderDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Оформление и оплата заказов на билеты.
 */
@RestController
@RequestMapping("/api/digest/orders")
public class OrderApiController {

    private final OrderService orderService;
    private final OrderViewService orderViewService;
    private final CurrentUserProvider currentUserProvider;

    public OrderApiController(OrderService orderService,
                              OrderViewService orderViewService,
                              CurrentUserProvider currentUserProvider) {
        this.orderService = orderService;
        this.orderViewService = orderViewService;
        this.currentUserProvider = currentUserProvider;
    }

    @PostMapping
    public OrderDto create(@Valid @RequestBody CreateOrderRequest request) {
        DigestUser user = currentUserProvider.require();
        OrderResult result = orderService.createOrder(
                user.userId(),
                request.getEventId(),
                request.getTicketTypeId(),
                request.getQuantity(),
                request.getIdempotencyKey());
        return orderViewService.toDto(result.order(), result.tickets());
    }

    /** Демо-оплата: подтверждает заказ и выдаёт билеты. */
    @PostMapping("/{id}/pay")
    public OrderDto pay(@PathVariable Long id) {
        DigestUser user = currentUserProvider.require();
        OrderResult result = orderService.payOrder(id, user.userId());
        return orderViewService.toDto(result.order(), result.tickets());
    }

    @GetMapping("/{id}")
    public OrderDto get(@PathVariable Long id) {
        DigestUser user = currentUserProvider.require();
        OrderResult result = orderService.getOwnOrder(id, user.userId());
        return orderViewService.toDto(result.order(), result.tickets());
    }
}
