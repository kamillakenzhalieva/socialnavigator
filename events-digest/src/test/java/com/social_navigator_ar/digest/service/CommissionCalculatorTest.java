package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.config.DigestProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CommissionCalculatorTest {

    private final CommissionCalculator calculator = buildCalculator(new BigDecimal("0.03"));

    private static CommissionCalculator buildCalculator(BigDecimal rate) {
        DigestProperties properties = new DigestProperties();
        properties.getCommission().setRate(rate);
        return new CommissionCalculator(properties);
    }

    @Test
    void splitsOneHundredWithThreePercent() {
        CommissionResult result = calculator.split(new BigDecimal("100.00"), 1);
        assertThat(result.total()).isEqualByComparingTo("100.00");
        assertThat(result.commission()).isEqualByComparingTo("3.00");
        assertThat(result.organizer()).isEqualByComparingTo("97.00");
    }

    @Test
    void roundsHalfUpToKopecks() {
        // 10.50 * 0.03 = 0.315 -> 0.32
        CommissionResult result = calculator.split(new BigDecimal("10.50"), 1);
        assertThat(result.commission()).isEqualByComparingTo("0.32");
        assertThat(result.organizer()).isEqualByComparingTo("10.18");
    }

    @Test
    void handlesRepeatingDecimals() {
        // 33.33 * 0.03 = 0.9999 -> 1.00
        CommissionResult result = calculator.split(new BigDecimal("33.33"), 1);
        assertThat(result.commission()).isEqualByComparingTo("1.00");
        assertThat(result.organizer()).isEqualByComparingTo("32.33");
    }

    @Test
    void freeTicketHasZeroCommission() {
        CommissionResult result = calculator.split(BigDecimal.ZERO, 1);
        assertThat(result.total()).isEqualByComparingTo("0.00");
        assertThat(result.commission()).isEqualByComparingTo("0.00");
        assertThat(result.organizer()).isEqualByComparingTo("0.00");
    }

    @Test
    void multipliesByQuantityThenCommission() {
        CommissionResult result = calculator.split(new BigDecimal("150.00"), 3);
        assertThat(result.total()).isEqualByComparingTo("450.00");
        assertThat(result.commission()).isEqualByComparingTo("13.50");
        assertThat(result.organizer()).isEqualByComparingTo("436.50");
    }

    @Test
    void totalAlwaysEqualsCommissionPlusOrganizer() {
        for (String price : List.of("0.01", "9.99", "19.99", "123.45", "999.99")) {
            CommissionResult result = calculator.split(new BigDecimal(price), 7);
            assertThat(result.commission().add(result.organizer()))
                    .as("сумма для цены %s", price)
                    .isEqualByComparingTo(result.total());
        }
    }

    @Test
    void perTicketSplitSumsToOrderTotal() {
        BigDecimal unitPrice = new BigDecimal("10.05");
        int quantity = 3;
        CommissionResult order = calculator.split(unitPrice, quantity);
        List<TicketSplit> splits = calculator.splitPerTicket(unitPrice, quantity);

        assertThat(splits).hasSize(quantity);
        BigDecimal sumPrice = splits.stream().map(TicketSplit::price).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal sumCommission = splits.stream().map(TicketSplit::commission).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal sumOrganizer = splits.stream().map(TicketSplit::organizer).reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(sumPrice).isEqualByComparingTo(order.total());
        assertThat(sumCommission).isEqualByComparingTo(order.commission());
        assertThat(sumOrganizer).isEqualByComparingTo(order.organizer());
    }

    @Test
    void perTicketSplitForFreeTicketHasNoRemainderIssues() {
        List<TicketSplit> splits = calculator.splitPerTicket(BigDecimal.ZERO, 4);
        assertThat(splits).hasSize(4);
        assertThat(splits).allSatisfy(split -> {
            assertThat(split.price()).isEqualByComparingTo("0.00");
            assertThat(split.commission()).isEqualByComparingTo("0.00");
            assertThat(split.organizer()).isEqualByComparingTo("0.00");
        });
    }
}
