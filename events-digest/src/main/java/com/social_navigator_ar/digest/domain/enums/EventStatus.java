package com.social_navigator_ar.digest.domain.enums;

/**
 * Статус мероприятия.
 */
public enum EventStatus {
    DRAFT("Черновик", "dg-badge--muted"),
    PUBLISHED("Опубликовано", "dg-badge--success"),
    CANCELLED("Отменено", "dg-badge--danger"),
    FINISHED("Завершено", "dg-badge--muted");

    private final String displayName;
    private final String cssClass;

    EventStatus(String displayName, String cssClass) {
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
