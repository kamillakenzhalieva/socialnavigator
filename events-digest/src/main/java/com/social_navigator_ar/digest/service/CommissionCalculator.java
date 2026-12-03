package com.social_navigator_ar.digest.service;

import com.social_navigator_ar.digest.config.DigestProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Расчёт комиссии сайта (3% по умолчанию).
 * Все вычисления — через BigDecimal с округлением до копеек (HALF_UP).
 * Сумма организатору всегда равна итогу минус комиссия, поэтому разбивка сходится.
 */
@Component
public class CommissionCalculator {

    private static final int SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private final BigDecimal rate;

    public CommissionCalculator(DigestProperties properties) {
        this.rate = properties.getCommission().getRate();
    }

    /** Текущая ставка комиссии (например, 0.03 для 3%). */
    public BigDecimal rate() {
        return rate;
    }

    /**
     * Разбивка заказа: итог = unitPrice × quantity, комиссия = итог × ставка,
     * организатору = итог − комиссия.
     */
    public CommissionResult split(BigDecimal unitPrice, int quantity) {
        BigDecimal safePrice = unitPrice == null ? BigDecimal.ZERO : unitPrice;
        BigDecimal total = safePrice.multiply(BigDecimal.valueOf(quantity)).setScale(SCALE, ROUNDING);
        BigDecimal commission = total.multiply(rate).setScale(SCALE, ROUNDING);
        BigDecimal organizer = total.subtract(commission);
        return new CommissionResult(total, commission, organizer);
    }

    /**
     * Разбивает суммы заказа по билетам. Остаток копеек уходит последнему билету,
     * поэтому сумма по билетам всегда равна сумме заказа.
     */
    public List<TicketSplit> splitPerTicket(BigDecimal unitPrice, int quantity) {
        if (quantity <= 0) {
            return Collections.emptyList();
        }
        CommissionResult order = split(unitPrice, quantity);

        BigDecimal remainingTotal = order.total();
        BigDecimal remainingCommission = order.commission();

        List<TicketSplit> splits = new ArrayList<>(quantity);
        BigDecimal divisor = BigDecimal.valueOf(quantity);
        for (int i = 1; i <= quantity; i++) {
            BigDecimal price;
            BigDecimal commission;
            if (i == quantity) {
                price = remainingTotal;
                commission = remainingCommission;
            } else {
                price = order.total().divide(divisor, SCALE, RoundingMode.DOWN);
                commission = order.commission().divide(divisor, SCALE, RoundingMode.DOWN);
                remainingTotal = remainingTotal.subtract(price);
                remainingCommission = remainingCommission.subtract(commission);
            }
            splits.add(new TicketSplit(price, commission, price.subtract(commission)));
        }
        return splits;
    }
}
