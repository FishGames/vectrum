package io.github.fishgames.vectrum.world;

import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.Connection;
import io.github.fishgames.vectrum.block.EndpointMode;
import io.github.fishgames.vectrum.block.WirelessBlock;
import io.github.fishgames.vectrum.core.diagnosis.Diagnosis;
import io.github.fishgames.vectrum.core.diagnosis.FlowReason;
import io.github.fishgames.vectrum.core.diagnosis.SourceFacts;
import io.github.fishgames.vectrum.core.diagnosis.TargetFacts;
import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.network.Network;
import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.logistics.Filters;
import io.github.fishgames.vectrum.logistics.Target;
import io.github.fishgames.vectrum.transfer.Port;
import io.github.fishgames.vectrum.transfer.Ports;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Flow diagnosis of port sides and wireless transporters.
 * <ul>
 * <li>{@link #ofSide}: one entry per transport type with a storage at the side</li>
 * <li>{@link #ofWireless}: one entry per transport type with a sending or receiving channel</li>
 * <li>{@link #text}: reasons as a translatable line</li>
 * </ul>
 */
public final class PortDiagnosis {
    /** Ticks within which a transfer or delivery counts as recent, at least 100. */
    private static long recent() {
        return Math.max(100, 2L * VectrumConfig.get().idleIntervalMax());
    }

    /** Fill level from which a storage counts as full. */
    private static final double FULL = 0.999;

    private PortDiagnosis() {
    }

    /** Reasons for one transport type. */
    public record Entry(TransportType type, List<FlowReason> reasons) {
        public boolean hasProblem() {
            return reasons.stream().anyMatch(FlowReason::isProblem);
        }
    }

    /** Translatable line: {@code <type>: <reason>, <reason>}. */
    public static MutableComponent text(Entry entry) {
        MutableComponent line = Component.translatable("type.vectrum." + shortName(entry.type())).append(": ");
        for (int i = 0; i < entry.reasons().size(); i++) {
            if (i > 0) {
                line.append(", ");
            }
            line.append(Component.translatable("diagnosis.vectrum." + entry.reasons().get(i).id()));
        }
        return line;
    }

    private static String shortName(TransportType type) {
        return type.id().substring(type.id().indexOf(':') + 1);
    }

    /**
     * Diagnosis of a side of a cable or endpoint.
     * <ul>
     * <li>1. no storage at the side or a link side: empty list</li>
     * <li>2. role off: {@link FlowReason#SIDE_OFF}</li>
     * <li>3. role pull: {@link Diagnosis#forSource}; role push: {@link Diagnosis#forTarget}</li>
     * </ul>
     */
    public static List<Entry> ofSide(ServerLevel level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        List<Entry> result = new ArrayList<>();
        if (!(state.getBlock() instanceof ConduitBlock conduit) || conduit.isSignalBlock()) {
            return result;
        }
        Connection connection = conduit.connection(state, side);
        BlockPos neighbour = pos.relative(side);
        if (connection == Connection.LINK || !level.hasChunkAt(neighbour)) {
            return result;
        }
        LevelNetworks networks = LevelNetworks.get(level);
        EndpointMode mode = conduit.effectiveMode(networks, level, pos, side);
        // A universal pipe is explained for the type of its first channel
        List<TransportType> shown = conduit.hasTypeChoice()
                ? List.of(conduit.channelType(networks, level, pos, side, 0)) : conduit.transportTypes();
        for (TransportType type : shown) {
            Port port = Ports.find(type, level, neighbour, side.getOpposite());
            if (port == null) {
                continue;
            }
            List<FlowReason> reasons;
            if (mode == EndpointMode.OFF) {
                reasons = List.of(FlowReason.SIDE_OFF);
            } else if (mode == EndpointMode.SOURCE && TransportType.ENERGY.equals(type)
                    && conduit.passive(level, pos, side)) {
                // The neighbour pushes into the relay storage of the cable (E180)
                reasons = new ArrayList<>();
                reasons.add(FlowReason.RECEIVES_PUSH);
                reasons.addAll(Diagnosis.forSource(sourceFacts(level, networks, type, pos, side, neighbour, port,
                        true)));
            } else if (mode == EndpointMode.SOURCE) {
                reasons = Diagnosis.forSource(sourceFacts(level, networks, type, pos, side, neighbour, port, false));
            } else {
                reasons = Diagnosis.forTarget(targetFacts(level, networks, type, pos, side, port));
            }
            result.add(new Entry(type, reasons));
        }
        return result;
    }

    private static SourceFacts sourceFacts(ServerLevel level, LevelNetworks networks, TransportType type,
                                           BlockPos pos, Direction side, BlockPos sourcePos, Port source,
                                           boolean relay) {
        Network network = networks.networkAt(type, pos);
        long now = level.getGameTime();
        LevelNetworks.TransferRecord last = networks.lastTransfer(pos, side, type);
        boolean recent = last != null && now - last.tick() <= recent();
        long moved = recent ? last.moved() : 0;
        long budget = recent ? last.budget() : 0;
        boolean known = TransportType.ITEM.equals(type) || TransportType.FLUID.equals(type)
                || TransportType.ENERGY.equals(type) || TransportType.SOURCE.equals(type);
        boolean empty = known && !relay && source.fillLevel() <= 0;
        boolean refuses = known && !relay && !empty && !source.canGive(Port.ALL);
        if (network == null) {
            return new SourceFacts(false, empty, 0, 0, 0, 0, 0, 0, false, moved, budget, recent, refuses);
        }
        PortSettings own = networks.effectiveSettings(pos, side);
        int[] counts = classify(level, type, sourcePos, own, networks.reachableTargets(level, type, network));
        int unloaded = counts[4] + networks.unloadedEndpoints(level, type, network);
        return new SourceFacts(true, empty, counts[0], counts[1], counts[2], unloaded, counts[3], 0, false,
                moved, budget, recent, refuses);
    }

    /** Counts targets by state: open, full, filtered, missing, unloaded. */
    private static int[] classify(ServerLevel level, TransportType type, BlockPos sourcePos, PortSettings own,
                                  List<Target> targets) {
        int[] counts = new int[5];
        for (Target target : targets) {
            if (target.level() == level && target.inventory().equals(sourcePos)) {
                continue;
            }
            if (!target.level().hasChunkAt(target.inventory())) {
                counts[4]++;
                continue;
            }
            Port destination = Ports.find(type, target.level(), target.inventory(), target.side().getOpposite());
            if (destination == null) {
                counts[3]++;
            } else if (Diagnosis.passNothing(Filters.forType(type, own.filter()),
                    Filters.forType(type, target.settings().filter()))) {
                counts[2]++;
            } else if (destination.fillLevel() >= FULL) {
                counts[1]++;
            } else {
                counts[0]++;
            }
        }
        return counts;
    }

    private static TargetFacts targetFacts(ServerLevel level, LevelNetworks networks, TransportType type,
                                           BlockPos pos, Direction side, Port own) {
        Network network = networks.networkAt(type, pos);
        long received = networks.lastReceived(pos, side, type);
        boolean recent = received >= 0 && level.getGameTime() - received <= recent();
        int sources = network == null ? 0 : networks.sourceCount(level, type, network);
        return new TargetFacts(network != null, sources, own.fillLevel() >= FULL, recent);
    }

    /**
     * Diagnosis of a wireless transporter: one entry per type that has a sending or receiving channel.
     * <ul>
     * <li>no wireless network chosen: {@link FlowReason#NO_NETWORK}</li>
     * <li>a sending channel: {@link Diagnosis#forSource} over the receivers of its networks</li>
     * <li>receiving only: {@link FlowReason#NO_SOURCE} without another sender, otherwise recent deliveries</li>
     * </ul>
     */
    public static List<Entry> ofWireless(ServerLevel level, BlockPos pos) {
        List<Entry> result = new ArrayList<>();
        if (!(level.getBlockState(pos).getBlock() instanceof WirelessBlock block)) {
            return result;
        }
        WirelessRegistry registry = WirelessRegistry.get(level);
        LevelNetworks networks = LevelNetworks.get(level);
        java.util.Set<Integer> chosen = registry.networksOf(level, pos);
        long now = level.getGameTime();
        for (TransportType type : WirelessBlock.TYPES) {
            boolean sends = block.hasChannel(networks, level, pos, type, EndpointMode.SOURCE);
            boolean receives = block.hasChannel(networks, level, pos, type, EndpointMode.TARGET);
            if (!sends && !receives) {
                continue;
            }
            if (chosen.isEmpty()) {
                result.add(new Entry(type, List.of(FlowReason.NO_NETWORK)));
                continue;
            }
            if (sends) {
                result.add(new Entry(type, Diagnosis.forSource(wirelessSource(level, registry, networks, type, pos,
                        chosen, now))));
                continue;
            }
            int senders = registry.senderCount(level.getServer(), type, chosen, WirelessRegistry.coord(level, pos));
            boolean recent = false;
            for (Direction side : Sides.ALL) {
                long received = networks.lastReceived(pos, side, type);
                recent |= received >= 0 && now - received <= recent();
            }
            result.add(new Entry(type, Diagnosis.forTarget(new TargetFacts(true, senders, false, recent))));
        }
        return result;
    }

    private static SourceFacts wirelessSource(ServerLevel level, WirelessRegistry registry, LevelNetworks networks,
                                              TransportType type, BlockPos pos, java.util.Set<Integer> chosen,
                                              long now) {
        WirelessRegistry.Receivers receivers = registry.receivers(level.getServer(), type, chosen, level,
                networks.blockUpgrades(pos));
        boolean anySource = false;
        boolean allEmpty = true;
        long moved = 0;
        boolean recent = false;
        boolean known = TransportType.ITEM.equals(type) || TransportType.FLUID.equals(type)
                || TransportType.ENERGY.equals(type) || TransportType.SOURCE.equals(type);
        for (Direction side : Sides.ALL) {
            BlockPos neighbour = pos.relative(side);
            if (!level.hasChunkAt(neighbour)) {
                continue;
            }
            Port port = Ports.find(type, level, neighbour, side.getOpposite());
            if (port != null) {
                anySource = true;
                allEmpty &= known && port.fillLevel() <= 0;
            }
            LevelNetworks.TransferRecord last = networks.lastTransfer(pos, side, type);
            if (last != null && now - last.tick() <= recent()) {
                recent = true;
                moved += last.moved();
                
            }
        }
        int[] counts = classify(level, type, pos, PortSettings.DEFAULT, receivers.targets());
        int unloaded = counts[4] + receivers.unloaded();
        return new SourceFacts(true, anySource && allEmpty, counts[0], counts[1], counts[2], unloaded, counts[3],
                receivers.locked(), true, moved, 0, recent);
    }
}
