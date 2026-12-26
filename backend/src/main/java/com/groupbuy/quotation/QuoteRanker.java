package com.groupbuy.quotation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Ranks offers by final on-road total, not by advertised discount. */
public final class QuoteRanker {

    private QuoteRanker() {
    }

    public record Candidate(Long id, BigDecimal total, Instant updatedAt) {
    }

    public record Ranked(Long id, int rank, BigDecimal total, BigDecimal savingsVsHighest, boolean best) {
    }

    public static List<Ranked> rank(List<Candidate> candidates) {
        if (candidates.isEmpty()) {
            return List.of();
        }
        List<Candidate> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator.comparing(Candidate::total)
                .thenComparing(Candidate::updatedAt)
                .thenComparing(Candidate::id));
        BigDecimal highest = sorted.get(sorted.size() - 1).total();

        List<Ranked> result = new ArrayList<>();
        int rank = 0;
        BigDecimal previous = null;
        for (int i = 0; i < sorted.size(); i++) {
            Candidate c = sorted.get(i);
            if (previous == null || c.total().compareTo(previous) != 0) {
                rank = i + 1;
                previous = c.total();
            }
            result.add(new Ranked(c.id(), rank, c.total(), highest.subtract(c.total()), rank == 1));
        }
        return result;
    }
}
