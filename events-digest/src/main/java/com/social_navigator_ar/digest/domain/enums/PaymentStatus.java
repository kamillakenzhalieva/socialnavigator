package com.social_navigator_ar.digest.domain.enums;

/**
 * Статус платежа. На первом этапе используется демо-провайдер.
 */
public enum PaymentStatus {
    INITIATED,
    SUCCEEDED,
    FAILED,
    CANCELLED
}
