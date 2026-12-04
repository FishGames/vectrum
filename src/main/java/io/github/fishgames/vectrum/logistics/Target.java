package io.github.fishgames.vectrum.logistics;

import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.routing.ResourceFilter;
import io.github.fishgames.vectrum.core.transport.TransportType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * Routing target: channel {@code channel} of port side {@code side} of the network block {@code endpoint} in
 * {@code level}, reaching the storage at {@code inventory} through its face {@code access}, with a snapshot of its port
 * {@code settings} and the part of their filter that applies to the transport type ({@code filter}). Two targets are
 * equal when level, endpoint, side and channel are equal.
 */
public record Target(ServerLevel level, BlockPos endpoint, Direction side, int channel, Direction access,
                     BlockPos inventory, PortSettings settings, ResourceFilter filter) {
    /** Channel 0, accessed through the face towards the cable. */
    public static Target of(TransportType type, ServerLevel level, BlockPos endpoint, Direction side,
                            BlockPos inventory, PortSettings settings) {
        return of(type, level, endpoint, side, 0, side.getOpposite(), inventory, settings);
    }

    public static Target of(TransportType type, ServerLevel level, BlockPos endpoint, Direction side, int channel,
                            Direction access, BlockPos inventory, PortSettings settings) {
        return new Target(level, endpoint, side, channel, access, inventory, settings,
                Filters.forType(type, settings.filter()));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Target that && level == that.level && side == that.side && channel == that.channel
                && endpoint.equals(that.endpoint);
    }

    @Override
    public int hashCode() {
        return ((31 * System.identityHashCode(level) + endpoint.hashCode()) * 31 + side.ordinal()) * 31 + channel;
    }
}
