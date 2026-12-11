package io.github.fishgames.vectrum.core.util;

import java.util.Arrays;
import java.util.Comparator;

/**
 * Even split of an amount of energy among receivers, like Mekanism's cables (E183): every receiver gets the same share,
 * a receiver that needs less than its share gets only that, and what is left goes to the others.
 */
public final class EnergySplit {
    private EnergySplit() {
    }

    /**
     * Splits {@code budget} among receivers.
     *
     * @param needs the most each receiver takes now (negative counts as zero)
     * @return the amount per receiver in the order of {@code needs}; never more than its need, in sum never more than
     * {@code budget}
     */
    public static long[] split(long budget, long[] needs) {
        int count = needs.length;
        long[] shares = new long[count];
        if (budget <= 0 || count == 0) {
            return shares;
        }
        Integer[] order = new Integer[count];
        for (int i = 0; i < count; i++) {
            order[i] = i;
        }
        // Smallest need first, so that what it leaves over reaches the larger ones
        Arrays.sort(order, Comparator.comparingLong(i -> Math.max(0, needs[i])));
        long remaining = budget;
        int left = count;
        for (int index : order) {
            long need = Math.max(0, needs[index]);
            // Rounded up, so that a small amount still reaches the first receivers instead of none
            long share = remaining / left + (remaining % left == 0 ? 0 : 1);
            long give = Math.min(need, Math.min(share, remaining));
            shares[index] = give;
            remaining -= give;
            left--;
        }
        return shares;
    }
}
