package com.social_navigator_ar.digest.domain.enums;

/**
 * Статус заказа на билеты.
 */
public enum OrderStatus {
    PENDING_PAYMENT("Ожидает оплаты", "dg-badge--warning"),
    PAID("Оплачен", "dg-badge--success"),
    FREE("Бесплатно", "dg-badge--info"),
    FAILED("Ошибка оплаты", "dg-badge--danger"),
    EXPIRED("Истёк", "dg-badge--muted"),
    REFUNDED("Возврат", "dg-badge--muted");

    private final String displayName;
    private final String cssClass;

    OrderStatus(String displayName, String cssClass) {
        this.displayName = displayName;
        this.cssClass = cssClass;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getCssClass() {
        return cssClass;
    }
}
