package com.social_navigator_ar.digest.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Периодически освобождает места по истёкшим броням.
 */
@Component
public class OrderHoldScheduler {

    private final OrderService orderService;

    public OrderHoldScheduler(OrderService orderService) {
        this.orderService = orderService;
    }

    @Scheduled(fixedDelayString = "60000", initialDelayString = "30000")
    public void releaseExpiredHolds() {
        orderService.expireHolds();
    }
}
