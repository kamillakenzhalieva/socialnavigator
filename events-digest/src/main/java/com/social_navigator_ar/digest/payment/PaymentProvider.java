package com.social_navigator_ar.digest.payment;

import com.social_navigator_ar.digest.domain.EventOrder;

/**
 * Порт платёжного провайдера.
 * На первом этапе подключён DemoPaymentProvider; позже добавляется внешний шлюз/касса
 * (например, ЮKassa) и выбирается свойством digest.payment.provider без правок OrderService.
 */
public interface PaymentProvider {

    /** Короткое имя провайдера (demo, yookassa ...). */
    String name();

    /** Пытается списать сумму заказа. В демо-режиме всегда успешно. */
    PaymentResult charge(EventOrder order);
}
