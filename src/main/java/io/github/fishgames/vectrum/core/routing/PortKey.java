package io.github.fishgames.vectrum.core.routing;

import io.github.fishgames.vectrum.core.network.BlockCoord;
import io.github.fishgames.vectrum.core.network.Direction;

import java.util.Objects;

/**
 * One channel of a port side: the network block at {@code pos}, the side facing the storage and the channel number
 * (0 to {@link #CHANNELS} - 1).
 */
public record PortKey(BlockCoord pos, Direction side, int channel) {
    /** Number of channels a port side can have at most. */
    public static final int CHANNELS = 9;
    /** Number of channel slots of a block: every side with every channel. */
    public static final int PER_BLOCK = Direction.VALUES.length * CHANNELS;

    public PortKey {
        Objects.requireNonNull(pos, "pos");
        Objects.requireNonNull(side, "side");
        if (channel < 0 || channel >= CHANNELS) {
            throw new IllegalArgumentException("channel " + channel);
        }
    }

    /** Channel 0 of the side. */
    public PortKey(BlockCoord pos, Direction side) {
        this(pos, side, 0);
    }

    /** Index of a side and channel inside the per-block arrays. */
    public static int index(int side, int channel) {
        return side * CHANNELS + channel;
    }

    /** Index of this key inside the per-block arrays. */
    public int index() {
        return index(side.ordinal(), channel);
    }
}
