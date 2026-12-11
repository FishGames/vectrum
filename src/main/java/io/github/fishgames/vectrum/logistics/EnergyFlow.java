package io.github.fishgames.vectrum.logistics;

import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.transfer.Port;
import io.github.fishgames.vectrum.transfer.Ports;
import io.github.fishgames.vectrum.transfer.RunLimit;
import io.github.fishgames.vectrum.world.LevelNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Helpers of the energy hand-over shared by the pulling cable side and the storage of the relay (E180, E183). */
public final class EnergyFlow {
    private EnergyFlow() {
    }

    /** The targets of all priority groups as one list; energy has no priorities. */
    public static List<Target> flatten(List<List<Target>> groups) {
        if (groups.size() == 1) {
            return groups.get(0);
        }
        List<Target> all = new ArrayList<>();
        for (List<Target> group : groups) {
            all.addAll(group);
        }
        return all;
    }

    /**
     * The most a target may take from this source side now, or 0 when it is not available: same storage as the source,
     * chunk not loaded, no time left, backed off after a refusal, or its own delay has not passed. The chosen quantity
     * of a push channel limits the amount per transfer.
     */
    public static long cap(ServerLevel level, LevelNetworks networks, BlockPos pos, Direction side, int channel,
                           Target target, BlockPos excludedStorage, long now, long max) {
        ServerLevel targetLevel = target.level();
        if ((targetLevel == level && target.inventory().equals(excludedStorage))
                || !targetLevel.hasChunkAt(target.inventory())) {
            return 0;
        }
        if (WorkBudget.exhausted() || RunLimit.expired()) {
            return 0;
        }
        if (networks.isSleeping(TransportType.ENERGY, pos, side, channel, target, now)) {
            return 0;
        }
        PortSettings own = target.settings();
        if (own.delay() > 0 && !LevelNetworks.get(targetLevel).canReceive(target.endpoint(), target.side(),
                target.channel(), now)) {
            return 0;
        }
        return own.quantity() > 0 ? Math.min(max, own.quantity()) : max;
    }

    /** The storage of a target, looked up once per round. */
    public static Port port(Target target, Map<Target, Port> cache) {
        Port port = cache.get(target);
        if (port == null && !cache.containsKey(target)) {
            port = target.level().hasChunkAt(target.inventory())
                    ? Ports.find(TransportType.ENERGY, target.level(), target.inventory(), target.access())
                    : null;
            cache.put(target, port);
        }
        return port;
    }

    /** Records a delivery: clears the back-off of the target and notes the arrival at its side. */
    public static void delivered(LevelNetworks networks, TransportType type, BlockPos pos, Direction side, int channel,
                                 Target target, long now, long amount) {
        PortSettings own = target.settings();
        LevelNetworks targetNetworks = LevelNetworks.get(target.level());
        if (own.delay() > 0) {
            targetNetworks.noteReceiveRun(target.endpoint(), target.side(), target.channel(), now, own.delay());
        }
        networks.noteHit(type, pos, side, channel, target);
        targetNetworks.noteReceived(target.endpoint(), target.side(), target.channel(), type, now);
    }
}
