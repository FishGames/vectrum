package io.github.fishgames.vectrum.transfer;

import java.util.function.Predicate;

/**
 * Loader-independent access to a storage at a block side (item inventory, fluid tank, energy storage).
 *
 * <p>Units per transport type: items in pieces, fluids in millibuckets (mB), energy in FE.
 *
 * <p>The filter receives resource ids (e.g. {@code "minecraft:cobblestone"}), see {@link ResourceIds}. Energy has no
 * resource types and ignores the filter.
 */
public interface Port {
    /** Filter that accepts everything. */
    Predicate<String> ALL = id -> true;

    /**
     * Moves up to {@code max} units from this port into {@code target}, limited to resources accepted by
     * {@code filter}.
     *
     * @return number of units actually moved
     */
    long moveTo(Port target, long max, Predicate<String> filter);

    /**
     * Like {@link #moveTo(Port, long, Predicate)}, limited to {@code maxTypes} distinct resource types (items only;
     * fluids and energy ignore the value).
     */
    default long moveTo(Port target, long max, Predicate<String> filter, int maxTypes) {
        return moveTo(target, max, filter);
    }

    /**
     * Like {@link #moveTo(Port, long, Predicate, int)}; does not take the types held in {@code log} (may be null) and
     * adds the types it was held back from by the type limit although the target would have taken them.
     */
    default long moveTo(Port target, long max, Predicate<String> filter, int maxTypes, TypeLog log) {
        return moveTo(target, max, filter, maxTypes);
    }

    /** Move without a filter. */
    default long moveTo(Port target, long max) {
        return moveTo(target, max, ALL);
    }

    /**
     * Whether the port holds something that {@code filter} lets through. {@code false} guarantees that a move with the
     * same filter transfers nothing; {@code true} promises nothing.
     */
    default boolean canGive(Predicate<String> filter) {
        return true;
    }

    /** Units held in the storage, or {@link Long#MAX_VALUE} when not determinable. */
    default long storedUnits() {
        return Long.MAX_VALUE;
    }

    /**
     * Energy only: the amount of up to {@code max} the storage takes at the moment (a probe, nothing is moved); the
     * other types return {@code max}.
     */
    default long acceptable(long max) {
        return max;
    }

    /** Energy only: puts up to {@code amount} into the storage; returns what it took. The other types take nothing. */
    default long insert(long amount) {
        return 0;
    }

    /** Energy only: what the storage reports about itself on this face; {@code null} for the other types. */
    default io.github.fishgames.vectrum.core.routing.EnergyTraits energyTraits() {
        return null;
    }

    /** Fill level from 0 (empty) to 1 (full); 0 when not determinable. */
    default double fillLevel() {
        return 0;
    }
}
