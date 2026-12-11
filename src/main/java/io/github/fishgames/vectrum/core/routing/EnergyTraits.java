package io.github.fishgames.vectrum.core.routing;

/**
 * What an energy storage reports about itself on one face (E180). {@code extract} and {@code receive} are its
 * {@code canExtract} and {@code canReceive} flags, {@code capacity} its maximum energy.
 */
public record EnergyTraits(boolean extract, boolean receive, long capacity) {
    /**
     * Role a cable side starts with when it first meets the storage: a block that only gives is pulled from, one that
     * only takes is pushed into, one that does both is pushed into (the safe choice: the cable only delivers and never
     * drains it), and one that reports neither (a Flux Networks point, which pushes by itself) is pulled.
     */
    public ChannelRole startRole() {
        if (extract && !receive) {
            return ChannelRole.PULL;
        }
        if (receive) {
            return ChannelRole.PUSH;
        }
        return ChannelRole.PULL;
    }

    /**
     * Whether the cable has to offer a storage of its own at this contact so that the neighbour can push into it: the
     * neighbour reports neither flag, but a capacity above zero. Placeholder storages report a capacity of zero and
     * do not qualify.
     */
    public boolean needsRelay() {
        return !extract && !receive && capacity > 0;
    }
}
