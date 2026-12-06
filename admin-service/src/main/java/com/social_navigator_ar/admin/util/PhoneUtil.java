package com.social_navigator_ar.admin.util;

/** Номера телефонов: приведение к единому виду и красивый вывод. */
public final class PhoneUtil {

    private PhoneUtil() { }

    /** «8 (900) 123-45-67», «+7 900 123 45 67», «9001234567» → «+79001234567»; не телефон — null. */
    public static String normalize(String raw) {
        String d = raw == null ? "" : raw.replaceAll("\\D", "");
        if (d.length() == 11 && (d.startsWith("7") || d.startsWith("8"))) d = d.substring(1);
        if (d.length() != 10 || d.charAt(0) != '9' && d.charAt(0) != '8' && d.charAt(0) != '4' && d.charAt(0) != '3') return null;
        return "+7" + d;
    }

    /** «+79001234567» → «+7 (900) 123-45-67». Если формат другой — возвращает как есть. */
    public static String pretty(String phone) {
        if (phone == null || phone.isBlank()) return "";
        String d = phone.replaceAll("\\D", "");
        if (d.length() == 11 && (d.startsWith("7") || d.startsWith("8"))) d = d.substring(1);
        if (d.length() != 10) return phone;
        return "+7 (" + d.substring(0, 3) + ") " + d.substring(3, 6) + "-" + d.substring(6, 8) + "-" + d.substring(8);
    }
}
