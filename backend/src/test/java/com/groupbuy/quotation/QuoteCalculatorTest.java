package com.groupbuy.quotation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.groupbuy.common.ApiException;
import com.groupbuy.quotation.QuoteCalculator.Line;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuoteCalculatorTest {

    private static Line line(ItemType type, String amount) {
        return new Line(type, type.name(), new BigDecimal(amount));
    }

    private static List<Line> base() {
        return new ArrayList<>(List.of(
                line(ItemType.EX_SHOWROOM, "1100000"),
                line(ItemType.REGISTRATION, "100000"),
                line(ItemType.INSURANCE, "60000")));
    }

    @Test
    void addsChargesAndSubtractsDiscounts() {
        List<Line> lines = base();
        lines.add(line(ItemType.ACCESSORY, "20000"));
        lines.add(line(ItemType.DEALER_DISCOUNT, "30000"));
        lines.add(line(ItemType.MANUFACTURER_DISCOUNT, "10000"));
        assertEquals(0, QuoteCalculator.total(lines).compareTo(new BigDecimal("1240000")));
        assertEquals(0, QuoteCalculator.totalDiscounts(lines).compareTo(new BigDecimal("40000")));
        assertEquals(0, QuoteCalculator.exShowroom(lines).compareTo(new BigDecimal("1100000")));
    }

    @Test
    void insuranceIsRequired() {
        List<Line> lines = base();
        lines.removeIf(l -> l.type() == ItemType.INSURANCE);
        assertThrows(ApiException.class, () -> QuoteCalculator.total(lines));
    }

    @Test
    void requiredLinesCannotBeDuplicated() {
        List<Line> lines = base();
        lines.add(line(ItemType.REGISTRATION, "5000"));
        assertThrows(ApiException.class, () -> QuoteCalculator.total(lines));
    }

    @Test
    void negativeAmountsAreRejected() {
        List<Line> lines = base();
        lines.add(line(ItemType.ACCESSORY, "-1"));
        assertThrows(ApiException.class, () -> QuoteCalculator.total(lines));
    }

    @Test
    void discountsCannotPushTotalToZero() {
        List<Line> lines = base();
        lines.add(line(ItemType.DEALER_DISCOUNT, "2000000"));
        assertThrows(ApiException.class, () -> QuoteCalculator.total(lines));
    }
}
