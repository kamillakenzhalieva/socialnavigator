package com.social_navigator_ar.digest.domain.enums;

/**
 * Категория мероприятия. Отображается цветной пилюлей на карточке события.
 */
public enum EventCategory {
    EDUCATION("Образование", "#2563EB"),
    SOCIAL("Социальная помощь", "#0D9488"),
    MEDICAL("Медицина", "#16A34A"),
    LEGAL("Юридические услуги", "#7C3AED"),
    PSYCHOLOGY("Психология", "#DC2626"),
    CULTURE("Культура и досуг", "#EA580C"),
    SPORT("Спорт", "#0891B2"),
    LEISURE("Отдых и развлечения", "#DB2777"),
    OTHER("Другое", "#64748B");

    private final String displayName;
    private final String color;

    EventCategory(String displayName, String color) {
        this.displayName = displayName;
        this.color = color;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getColor() {
        return color;
    }
}
