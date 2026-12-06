package com.social_navigator_ar.digest.payment;

/**
 * Результат платежа от провайдера.
 */
public record PaymentResult(PaymentOutcome outcome, String externalId, String rawPayload) {

    public enum PaymentOutcome {
        SUCCEEDED,
        FAILED,
        PENDING
    }

    public boolean isSucceeded() {
        return outcome == PaymentOutcome.SUCCEEDED;
    }
}
