package com.social_navigator_ar.digest.web.dto;

import org.junit.jupiter.api.Test;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Проверяет, что выражения из Thymeleaf-шаблонов корректно вычисляются на DTO-рекордах.
 * Особое внимание к boolean-компонентам (free, saleOpen): у рекордов нет is-getter,
 * и этот тест страхует шаблоны от несовместимости при обновлении Spring.
 */
class SpelDtoAccessTest {

    private final SpelExpressionParser parser = new SpelExpressionParser();

    private Object eval(String expression, Object root) {
        Expression parsed = parser.parseExpression(expression);
        return parsed.getValue(new StandardEvaluationContext(root));
    }

    @Test
    void eventCardComponentsAreAccessible() {
        EventCardDto card = new EventCardDto(1L, "Событие", "CULTURE", "Культура", "#EA580C",
                LocalDateTime.of(2026, 2, 3, 18, 30), "Площадка", "Адрес", 46.3, 48.0, 5L,
                new BigDecimal("150.00"), false, 7, 20, "Организатор", null,
                "PUBLISHED", "Опубликовано", "dg-badge--success", true);

        assertThat(eval("title", card)).isEqualTo("Событие");
        assertThat(eval("categoryColor", card)).isEqualTo("#EA580C");
        assertThat(eval("free", card)).isEqualTo(false);
        assertThat(eval("remaining", card)).isEqualTo(7);
        assertThat(eval("minPrice", card)).isEqualTo(new BigDecimal("150.00"));
    }

    @Test
    void ticketTypeComponentsAreAccessible() {
        TicketTypeDto type = new TicketTypeDto(9L, "Входной", new BigDecimal("0.00"), true,
                50, 0, 50, 4, null, null, true);

        assertThat(eval("name", type)).isEqualTo("Входной");
        assertThat(eval("free", type)).isEqualTo(true);
        assertThat(eval("saleOpen", type)).isEqualTo(true);
    }

    @Test
    void organizerEventComponentsAreAccessible() {
        OrganizerEventDto dto = new OrganizerEventDto(3L, "Концерт", "Культура", "#EA580C",
                LocalDateTime.now(), "PUBLISHED", "Опубликовано", "dg-badge--success",
                100, 12, 88, 4, new BigDecimal("1000.00"), new BigDecimal("30.00"),
                new BigDecimal("970.00"), List.of());

        assertThat(eval("sold", dto)).isEqualTo(12);
        assertThat(eval("commission", dto)).isEqualTo(new BigDecimal("30.00"));
        assertThat(eval("statusCssClass", dto)).isEqualTo("dg-badge--success");
    }

    @Test
    void digestUserFlagsAreAccessible() {
        com.social_navigator_ar.digest.integration.DigestUser provider =
                new com.social_navigator_ar.digest.integration.DigestUser(1L, "a@b.ru", "Имя", false,
                        "ORGANIZATION", 5L, "ORGANIZATION", true, "Организация", 7L);
        com.social_navigator_ar.digest.integration.DigestUser parent =
                new com.social_navigator_ar.digest.integration.DigestUser(2L, "c@d.ru", "Родитель", true,
                        "PARENT", null, null, false, null, null);

        assertThat(eval("verifiedProvider", provider)).isEqualTo(true);
        assertThat(eval("provider", provider)).isEqualTo(true);
        assertThat(eval("admin", provider)).isEqualTo(false);
        assertThat(eval("admin", parent)).isEqualTo(true);
        assertThat(eval("verifiedProvider", parent)).isEqualTo(false);
        assertThat(eval("organizerDisplayName", provider)).isEqualTo("Организация");
    }
}
