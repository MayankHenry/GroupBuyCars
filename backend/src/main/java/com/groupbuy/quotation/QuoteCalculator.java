package com.groupbuy.quotation;

import com.groupbuy.common.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;

/** Validates a quotation's price lines and computes the final on-road total. */
public final class QuoteCalculator {

    private static final Set<ItemType> REQUIRED_ONCE =
            EnumSet.of(ItemType.EX_SHOWROOM, ItemType.REGISTRATION, ItemType.INSURANCE);

    private QuoteCalculator() {
    }

    public record Line(ItemType type, String label, BigDecimal amount) {
    }

    public static BigDecimal total(List<Line> lines) {
        if (lines == null || lines.isEmpty()) {
            throw bad("At least one price line is required");
        }
        Map<ItemType, Integer> counts = new EnumMap<>(ItemType.class);
        BigDecimal total = BigDecimal.ZERO;
        for (Line line : lines) {
            if (line.type() == null || line.amount() == null || line.amount().signum() < 0) {
                throw bad("Every line needs a type and a zero or positive amount");
            }
            counts.merge(line.type(), 1, Integer::sum);
            BigDecimal amount = line.amount().setScale(2, RoundingMode.HALF_UP);
            total = line.type().isDeduction() ? total.subtract(amount) : total.add(amount);
        }
        for (ItemType required : REQUIRED_ONCE) {
            if (counts.getOrDefault(required, 0) != 1) {
                throw bad(required + " must appear exactly once");
            }
        }
        if (exShowroom(lines).signum() <= 0) {
            throw bad("Ex-showroom price must be greater than zero");
        }
        if (total.signum() <= 0) {
            throw bad("Total on-road price must be greater than zero");
        }
        return total;
    }

    public static BigDecimal exShowroom(List<Line> lines) {
        return sum(lines, false, ItemType.EX_SHOWROOM);
    }

    public static BigDecimal totalDiscounts(List<Line> lines) {
        return sum(lines, true, null);
    }

    private static BigDecimal sum(List<Line> lines, boolean deductionsOnly, ItemType only) {
        BigDecimal result = BigDecimal.ZERO;
        for (Line l : lines) {
            boolean match = deductionsOnly ? l.type().isDeduction() : l.type() == only;
            if (match) {
                result = result.add(l.amount().setScale(2, RoundingMode.HALF_UP));
            }
        }
        return result;
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}
