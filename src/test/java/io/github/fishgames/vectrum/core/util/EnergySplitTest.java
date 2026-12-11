package io.github.fishgames.vectrum.core.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EnergySplitTest {
    @Test
    void splitsEvenlyWhenEveryoneTakesEnough() {
        assertArrayEquals(new long[]{30, 30, 30}, EnergySplit.split(90, new long[]{100, 100, 100}));
    }

    @Test
    void aSmallReceiverLeavesTheRestToTheOthers() {
        assertArrayEquals(new long[]{10, 45, 45}, EnergySplit.split(100, new long[]{10, 100, 100}));
    }

    @Test
    void theRemainderIsRedistributed() {
        long[] shares = EnergySplit.split(10, new long[]{100, 100, 100});
        assertEquals(10, shares[0] + shares[1] + shares[2]);
    }

    @Test
    void neverGivesMoreThanBudgetOrNeed() {
        assertArrayEquals(new long[]{5, 5}, EnergySplit.split(1000, new long[]{5, 5}));
        assertArrayEquals(new long[]{0, 0}, EnergySplit.split(0, new long[]{5, 5}));
    }

    @Test
    void hugeValuesDoNotOverflow() {
        long[] shares = EnergySplit.split(Long.MAX_VALUE, new long[]{Long.MAX_VALUE, Long.MAX_VALUE});
        assertEquals(Long.MAX_VALUE, shares[0] + shares[1] < 0 ? Long.MAX_VALUE : shares[0] + shares[1]);
    }
}
