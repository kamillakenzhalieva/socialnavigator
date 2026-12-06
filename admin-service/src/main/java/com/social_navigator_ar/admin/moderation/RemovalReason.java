package com.social_navigator_ar.admin.moderation;

import java.util.List;

/**
 * Справочник заготовленных причин удаления/возврата отзыва.
 * Код (code) сохраняется в поле отзыва (например, "PROFANITY,INSULT"), чтобы можно было
 * восстановить, что именно выбрал админ.
 */
public enum RemovalReason {

    PROFANITY("PROFANITY", "Отзыв содержит нецензурную лексику"),
    INSULT("INSULT", "Отзыв содержит оскорбления"),
    SPAM("SPAM", "Реклама или спам"),
    OFFTOPIC("OFFTOPIC", "Не относится к организации / теме"),
    FAKE("FAKE", "Недостоверная информация"),
    PERSONAL("PERSONAL", "Раскрытие личных данных"),
    OTHER("OTHER", "Другое (опишите в комментарии)");

    private final String code;
    private final String text;

    RemovalReason(String code, String text) {
        this.code = code;
        this.text = text;
    }

    public String getCode() { return code; }
    public String getText() { return text; }

    public static RemovalReason byCode(String code) {
        if (code == null) return null;
        for (RemovalReason r : values()) if (r.code.equals(code)) return r;
        return null;
    }

    public static List<RemovalReason> all() {
        return List.of(values());
    }
}