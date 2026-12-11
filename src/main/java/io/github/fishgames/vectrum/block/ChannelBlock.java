package io.github.fishgames.vectrum.block;

import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.world.LevelNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.List;

/** A block whose sides have channels with their own settings: the quantity cables and the wireless transporter. */
public interface ChannelBlock {
    /** Types the block carries. */
    List<TransportType> transportTypes();

    /** Whether the block uses the channel screen (all of them except the blocks without ports). */
    boolean channels();

    /** Unlock rules of the settings. */
    LevelNetworks.Gating gating();

    /** Whether a channel can be set to one of several types. */
    boolean hasTypeChoice();

    /** Whether the block sends and receives over the air (wireless transporter): pull sends, push receives. */
    default boolean isWireless() {
        return false;
    }

    /** Type of a channel: the chosen one, otherwise taken from what the side faces. */
    TransportType channelType(LevelNetworks networks, Level level, BlockPos pos, Direction side, int channel);

    /** Role of a channel of {@code type} that has none chosen. */
    EndpointMode defaultMode(Level level, BlockPos neighbour, TransportType type);

    /** As above, for the side {@code side} of the block at {@code pos}; energy channels start by what the neighbour reports. */
    default EndpointMode defaultMode(Level level, BlockPos pos, Direction side, TransportType type) {
        return defaultMode(level, pos.relative(side), type);
    }

    /** Re-evaluates the block after a setting changed. */
    void refresh(Level level, BlockPos pos);
}
