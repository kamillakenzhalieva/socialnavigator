package com.social_navigator_ar.digest.web.page;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Хелпер форматирования для Thymeleaf (даты и деньги), доступен в шаблонах как @fmt.
 */
@Component("fmt")
public class FormatHelper {

    private static final Locale RU = Locale.forLanguageTag("ru");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMMM, HH:mm", RU);
    private static final DateTimeFormatter DATE_ONLY = DateTimeFormatter.ofPattern("d MMMM yyyy", RU);
    private static final DateTimeFormatter DATE_SHORT = DateTimeFormatter.ofPattern("dd.MM.yyyy", RU);
    private static final DateTimeFormatter TIME_ONLY = DateTimeFormatter.ofPattern("HH:mm", RU);
    private static final DateTimeFormatter DAY_NUM = DateTimeFormatter.ofPattern("dd", RU);
    private static final DateTimeFormatter MONTH_SHORT = DateTimeFormatter.ofPattern("LLL", RU);

    public String dateTime(LocalDateTime value) {
        return value == null ? "" : DATE_TIME.format(value);
    }

    public String date(LocalDateTime value) {
        return value == null ? "" : DATE_ONLY.format(value);
    }

    public String shortDate(LocalDateTime value) {
        return value == null ? "" : DATE_SHORT.format(value);
    }

    public String shortDate(LocalDate value) {
        return value == null ? "" : DATE_SHORT.format(value);
    }

    public String time(LocalDateTime value) {
        return value == null ? "" : TIME_ONLY.format(value);
    }

    public String day(LocalDateTime value) {
        return value == null ? "" : DAY_NUM.format(value);
    }

    public String month(LocalDateTime value) {
        return value == null ? "" : MONTH_SHORT.format(value);
    }

    /** Денежный формат: 1 234,50 ₽. */
    public String money(BigDecimal value) {
        if (value == null) {
            return "0 ₽";
        }
        BigDecimal scaled = value.setScale(2, RoundingMode.HALF_UP);
        boolean whole = scaled.stripTrailingZeros().scale() <= 0;
        String number = scaled.setScale(whole ? 0 : 2, RoundingMode.HALF_UP).toPlainString();
        StringBuilder grouped = new StringBuilder();
        int dot = number.indexOf('.');
        String intPart = dot < 0 ? number : number.substring(0, dot);
        String fracPart = dot < 0 ? "" : number.substring(dot);
        for (int i = 0; i < intPart.length(); i++) {
            if (i > 0 && (intPart.length() - i) % 3 == 0) {
                grouped.append(' ');
            }
            grouped.append(intPart.charAt(i));
        }
        return grouped.toString().replace('.', ',') + fracPart.replace('.', ',') + " ₽";
    }
}
