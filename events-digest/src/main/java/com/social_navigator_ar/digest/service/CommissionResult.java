package com.social_navigator_ar.digest.service;

import java.math.BigDecimal;

/**
 * Разбивка суммы заказа: итог, комиссия сайта и сумма организатору.
 * Гарантия: total = commission + organizer (копейка в копейку).
 */
public record CommissionResult(BigDecimal total, BigDecimal commission, BigDecimal organizer) {
}
