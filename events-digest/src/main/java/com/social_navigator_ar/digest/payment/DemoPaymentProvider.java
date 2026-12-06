package com.social_navigator_ar.digest.payment;

import com.social_navigator_ar.digest.domain.EventOrder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Демо-провайдер: имитирует успешную оплату без обращения к внешнему шлюзу.
 * Нужен для учебного сценария; архитектура готова к замене на реальную кассу.
 */
@Component
@ConditionalOnProperty(name = "digest.payment.provider", havingValue = "demo", matchIfMissing = true)
public class DemoPaymentProvider implements PaymentProvider {

    @Override
    public String name() {
        return "demo";
    }

    @Override
    public PaymentResult charge(EventOrder order) {
        String externalId = "DEMO-" + UUID.randomUUID();
        String payload = "{\"provider\":\"demo\",\"orderId\":%d,\"amount\":%s}"
                .formatted(order.getId(), order.getTotalAmount().toPlainString());
        return new PaymentResult(PaymentResult.PaymentOutcome.SUCCEEDED, externalId, payload);
    }
}
