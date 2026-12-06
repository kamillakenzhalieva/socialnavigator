package com.social_navigator_ar.digest.service;

import java.math.BigDecimal;

/**
 * Разбивка одного билета: цена, комиссия сайта, сумма организатору.
 */
public record TicketSplit(BigDecimal price, BigDecimal commission, BigDecimal organizer) {
}
