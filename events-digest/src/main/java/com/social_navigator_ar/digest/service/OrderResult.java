package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.domain.EventOrder;
import com.social_navigator_ar.digest.domain.Ticket;

import java.util.List;

/**
 * Результат оформления заказа: сам заказ и выданные билеты (для бесплатных — сразу).
 */
public record OrderResult(EventOrder order, List<Ticket> tickets) {
}
