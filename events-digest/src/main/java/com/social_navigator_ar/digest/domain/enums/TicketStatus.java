package com.social_navigator_ar.digest.domain.enums;

/**
 * Статус электронного билета.
 */
public enum TicketStatus {
    ACTIVE("Действителен", "dg-badge--success"),
    USED("Использован", "dg-badge--info"),
    CANCELLED("Отменён", "dg-badge--danger"),
    REFUNDED("Возврат", "dg-badge--muted");

    private final String displayName;
    private final String cssClass;

    TicketStatus(String displayName, String cssClass) {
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
