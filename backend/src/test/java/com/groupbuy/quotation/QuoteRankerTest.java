package com.groupbuy.quotation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.groupbuy.quotation.QuoteRanker.Candidate;
import com.groupbuy.quotation.QuoteRanker.Ranked;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuoteRankerTest {

    private static final Instant T0 = Instant.parse("2027-01-01T00:00:00Z");

    private static Candidate c(long id, String total, int minutesAfterStart) {
        return new Candidate(id, new BigDecimal(total), T0.plusSeconds(60L * minutesAfterStart));
    }

    @Test
    void lowestTotalWinsAndSavingsAreMeasuredAgainstTheHighestOffer() {
        List<Ranked> ranked = QuoteRanker.rank(List.of(
                c(1, "1250000", 0), c(2, "1200000", 1), c(4, "1300000", 2)));

        assertEquals(List.of(2L, 1L, 4L), ranked.stream().map(Ranked::id).toList());
        assertEquals(List.of(1, 2, 3), ranked.stream().map(Ranked::rank).toList());
        assertEquals(0, ranked.get(0).savingsVsHighest().compareTo(new BigDecimal("100000")));
        assertEquals(0, ranked.get(2).savingsVsHighest().compareTo(BigDecimal.ZERO));
        assertTrue(ranked.get(0).best());
        assertFalse(ranked.get(1).best());
    }

    @Test
    void equalTotalsShareARankAndEarlierOfferComesFirst() {
        List<Ranked> ranked = QuoteRanker.rank(List.of(
                c(1, "1250000", 0), c(2, "1200000", 5), c(3, "1200000", 1)));

        assertEquals(3L, ranked.get(0).id());
        assertEquals(2L, ranked.get(1).id());
        assertEquals(1, ranked.get(0).rank());
        assertEquals(1, ranked.get(1).rank());
        assertEquals(3, ranked.get(2).rank());
        assertTrue(ranked.get(1).best());
    }

    @Test
    void emptyInputGivesEmptyRanking() {
        assertTrue(QuoteRanker.rank(List.of()).isEmpty());
    }
}
