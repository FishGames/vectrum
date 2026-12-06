package io.github.fishgames.vectrum.logistics;

import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.EndpointMode;
import io.github.fishgames.vectrum.block.WirelessBlock;
import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.routing.RedstoneMode;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.transfer.Port;
import io.github.fishgames.vectrum.transfer.Ports;
import io.github.fishgames.vectrum.transfer.RunLimit;
import io.github.fishgames.vectrum.world.LevelNetworks;
import io.github.fishgames.vectrum.world.Sides;
import io.github.fishgames.vectrum.world.WirelessRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hand-over round of a wireless transporter.
 * <ul>
 * <li>Per side and channel that is due, has the role pull and faces a storage: take from the storage, give to the
 * receivers of every transporter that shares a wireless network (any dimension).</li>
 * <li>Sides that face a cable do not pull here: the cable network's sources reach the receivers through
 * {@link LevelNetworks#reachableGroups}.</li>
 * <li>Throughput and item types are unlimited ({@link WirelessBlock#UNLIMITED}) unless a channel chooses a smaller
 * quantity; the {@link WorkBudget} of the tick and the time limit of the run ({@link RunLimit}) still apply.</li>
 * <li>Routing cascade: filter, priority, distribution mode ({@link Transport}).</li>
 * </ul>
 */
public final class WirelessTransport {
    /** Result of {@link #run} for a block that sends nothing. */
    public static final long NOT_SENDING = -1;

    private WirelessTransport() {
    }

    /** @return units moved, or {@link #NOT_SENDING} when no channel of the block sends */
    public static long run(ServerLevel level, LevelNetworks networks, BlockPos pos, WirelessBlock block) {
        WirelessRegistry registry = WirelessRegistry.get(level);
        if (!registry.contains(level, pos)) {
            registry.register(level, pos);
        }
        networks.markWireless(pos);
        Set<Integer> wirelessNetworks = registry.networksOf(level, pos);
        RunLimit.start(VectrumConfig.get().runBudgetMicros());
        long now = level.getGameTime();
        long moved = 0;
        boolean sending = false;
        Boolean powered = null;
        Map<TransportType, Map<Target, Port>> destinations = new java.util.HashMap<>();
        for (Direction side : Sides.ALL) {
            BlockPos sourcePos = pos.relative(side);
            int channels = UpgradeEffects.channels(networks.upgrades(pos, side));
            for (int channel = 0; channel < channels; channel++) {
                if (networks.channelRole(pos, side, channel, WirelessBlock.DEFAULT_ROLE) != EndpointMode.SOURCE) {
                    continue;
                }
                sending = true;
                if (!networks.sideDue(pos, side, channel, now) || !level.hasChunkAt(sourcePos)
                        || level.getBlockState(sourcePos).getBlock() instanceof ConduitBlock) {
                    continue;
                }
                if (RunLimit.expired()) {
                    return moved;
                }
                PortSettings settings = networks.effectiveSettings(pos, side, channel, block.gating());
                if (settings.redstone() != RedstoneMode.IGNORE) {
                    if (powered == null) {
                        powered = level.hasNeighborSignal(pos);
                    }
                    if (!settings.redstone().allows(powered)) {
                        continue;
                    }
                }
                TransportType type = block.channelType(networks, level, pos, side, channel);
                List<List<Target>> groups = registry.receivers(level.getServer(), type, wirelessNetworks, level,
                        networks.blockUpgrades(pos)).groups();
                if (groups.isEmpty()) {
                    networks.noteSideRun(pos, side, channel, now);
                    continue;
                }
                Port source = Ports.find(type, level, sourcePos, LevelNetworks.accessFace(settings, side));
                if (source == null) {
                    networks.noteSideRun(pos, side, channel, now);
                    continue;
                }
                long budget = networks.throughput(type, pos, side, channel);
                moved += Transport.distribute(level, networks, type, pos, side, channel, source, sourcePos, groups,
                        budget, destinations.computeIfAbsent(type, key -> new IdentityHashMap<>()), settings.mode(),
                        networks.typedFilter(type, pos, side, channel, block.gating()), Integer.MAX_VALUE);
                networks.noteSideRun(pos, side, channel, now);
            }
        }
        return sending ? moved : NOT_SENDING;
    }
}
