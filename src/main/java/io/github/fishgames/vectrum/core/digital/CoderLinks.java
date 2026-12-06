package io.github.fishgames.vectrum.core.digital;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Coder links: which transport networks are connected through one digital network.
 *
 * <ul>
 * <li>Coders only couple with coders of the same digital network, that is, coders joined by network cables.</li>
 * <li>Each coder belongs to any number of wireless networks and sits in one transport network.</li>
 * <li>Two transport networks are linked when each has a coder in the digital network and these coders share at least
 * one wireless network.</li>
 * <li>Links are single-hop (no forwarding).</li>
 * </ul>
 */
public final class CoderLinks {
    private CoderLinks() {
    }

    /**
     * Coder in a digital network.
     *
     * @param pos      packed position (sort key)
     * @param networks wireless networks the coder belongs to
     * @param network  transport network id, or {@code -1} when it is in none
     */
    public record Coder(long pos, Set<Integer> networks, long network) {
    }

    /**
     * Partner coders of {@code ownNetwork}.
     *
     * <ul>
     * <li>1. collect the wireless networks of the coders in {@code ownNetwork}</li>
     * <li>2. sort all coders by position</li>
     * <li>3. per other network with a coder that shares one of them, keep the coder with the smallest position</li>
     * </ul>
     */
    public static List<Coder> partners(long ownNetwork, List<Coder> coders) {
        Set<Integer> own = new HashSet<>();
        for (Coder coder : coders) {
            if (coder.network() == ownNetwork) {
                own.addAll(coder.networks());
            }
        }
        List<Coder> sorted = new ArrayList<>(coders);
        sorted.sort((a, b) -> Long.compare(a.pos(), b.pos()));

        List<Coder> result = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Coder coder : sorted) {
            if (coder.network() >= 0 && coder.network() != ownNetwork && shares(own, coder.networks())
                    && seen.add(coder.network())) {
                result.add(coder);
            }
        }
        return result;
    }

    private static boolean shares(Set<Integer> a, Set<Integer> b) {
        for (int id : b) {
            if (a.contains(id)) {
                return true;
            }
        }
        return false;
    }
}
