package io.github.fishgames.vectrum.logistics;

import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.Connection;
import io.github.fishgames.vectrum.block.EndpointMode;
import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.network.Network;
import io.github.fishgames.vectrum.core.routing.DistributionMode;
import io.github.fishgames.vectrum.core.routing.PortKey;
import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.routing.RedstoneMode;
import io.github.fishgames.vectrum.core.routing.ResourceFilter;
import io.github.fishgames.vectrum.core.routing.Router;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.transfer.Port;
import io.github.fishgames.vectrum.transfer.TypeLog;
import io.github.fishgames.vectrum.transfer.Ports;
import io.github.fishgames.vectrum.transfer.RunLimit;
import io.github.fishgames.vectrum.world.LevelNetworks;
import io.github.fishgames.vectrum.world.Sides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.IdentityHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * Quantity transport (items, fluids, energy, gas): direct hand-over from source sides to target sides of the same
 * network; storage access goes through {@link Ports}. Energy is split evenly among the receivers every tick (E183).
 * <ul>
 * <li>Routing cascade: filter, priority, distribution mode ({@link Router}).</li>
 * <li>Source filter and target filter must both match; priority is a target setting, distribution mode a source
 * setting.</li>
 * <li>A source that holds nothing the filters let through moves nothing and costs no target lookups.</li>
 * <li>A target that refuses goods the source could give is skipped for a while ({@link LevelNetworks#noteMiss}).</li>
 * <li>Work stops for the tick when the {@link WorkBudget} is spent, and a run stops when its own time limit is spent
 * ({@link RunLimit}); the rest of the goods waits for the next run.</li>
 * </ul>
 */
public final class Transport {
    private Transport() {
    }

    /**
     * One hand-over round for a block.
     * <ul>
     * <li>1. for each quantity type of the block: look up network, throughput and target groups</li>
     * <li>2. for each source side that is due: distribute up to the throughput of that side</li>
     * </ul>
     *
     * @return units moved over all types and sides
     */
    public static long run(ServerLevel level, LevelNetworks networks, BlockPos pos, BlockState state,
                           ConduitBlock block) {
        if (!block.hasTransportSide(state)) {
            return 0;
        }
        RunLimit.start(VectrumConfig.get().runBudgetMicros());
        // Channels that are due now; each channel waits for its own interval after a run
        long now = level.getGameTime();
        List<TransportType> types = block.transportTypes();
        LevelNetworks.Gating gating = block.gating();
        // Channels to run, per type of the block: the pull channels
        long[] masks = new long[types.size()];
        long due = 0;
        Boolean powered = null;
        for (Direction side : Sides.ALL) {
            Connection connection = block.connection(state, side);
            if (connection != Connection.SOURCE && connection != Connection.TARGET) {
                continue;
            }
            int channels = UpgradeEffects.channels(networks.upgrades(pos, side));
            for (int channel = 0; channel < channels; channel++) {
                if (!networks.sideDue(pos, side, channel, now)) {
                    continue;
                }
                TransportType channelType = block.channelType(networks, level, pos, side, channel);
                EndpointMode role = networks.channelRole(block, level, pos, side, channel, channelType);
                if (role != EndpointMode.SOURCE) {
                    continue;
                }
                boolean energy = TransportType.ENERGY.equals(channelType);
                if (energy && block.passive(level, pos, side)) {
                    // The neighbour pushes into the cable's own storage (E180); there is nothing to pull from it
                    continue;
                }
                // Redstone control: a channel with a mode other than ignore only runs while the signal allows it;
                // energy has none (E183)
                RedstoneMode redstone = energy ? RedstoneMode.IGNORE
                        : networks.effectiveSettings(pos, side, channel, gating).redstone();
                if (redstone != RedstoneMode.IGNORE) {
                    if (powered == null) {
                        powered = level.hasNeighborSignal(pos);
                    }
                    if (!redstone.allows(powered)) {
                        continue;
                    }
                }
                long bit = 1L << PortKey.index(side.get3DDataValue(), channel);
                masks[types.indexOf(channelType)] |= bit;
                due |= bit;
            }
        }
        if (due == 0) {
            return 0;
        }
        long moved = 0;
        for (int i = 0; i < types.size(); i++) {
            TransportType type = types.get(i);
            if (masks[i] != 0 && type.behavior() == TransportType.Behavior.QUANTITY) {
                moved += run(level, networks, type, pos, block, gating, masks[i]);
            }
        }
        for (Direction side : Sides.ALL) {
            for (int channel = 0; channel < PortKey.CHANNELS; channel++) {
                if ((due & (1L << PortKey.index(side.get3DDataValue(), channel))) != 0) {
                    networks.noteSideRun(block.channelType(networks, level, pos, side, channel), pos, side, channel,
                            now);
                }
            }
        }
        return moved;
    }

    private static long run(ServerLevel level, LevelNetworks networks, TransportType type, BlockPos pos,
                            ConduitBlock block, LevelNetworks.Gating gating, long mask) {
        if (mask == 0) {
            return 0;
        }
        Network network = networks.networkAt(type, pos);
        if (network == null) {
            return 0;
        }
        List<List<Target>> groups = networks.reachableGroups(level, type, network);
        if (groups.isEmpty()) {
            return 0;
        }

        Map<Target, Port> destinations = null;
        long moved = 0;
        sides:
        for (Direction side : Sides.ALL) {
            BlockPos sourcePos = pos.relative(side);
            for (int channel = 0; channel < PortKey.CHANNELS; channel++) {
                // Every channel has its own interval, quantity and settings
                if ((mask & (1L << PortKey.index(side.get3DDataValue(), channel))) == 0) {
                    continue;
                }
                if (RunLimit.expired()) {
                    break sides;
                }
                long budget = networks.throughput(type, pos, side, channel);
                if (budget <= 0 || !level.hasChunkAt(sourcePos)) {
                    continue;
                }
                PortSettings settings = networks.effectiveSettings(pos, side, channel, gating);
                Port source = Ports.find(type, level, sourcePos, LevelNetworks.accessFace(settings, side));
                if (source == null) {
                    continue;
                }
                if (destinations == null) {
                    destinations = new IdentityHashMap<>();
                }
                moved += distribute(level, networks, type, pos, side, channel, source, sourcePos, groups, budget,
                        destinations, settings.mode(), networks.typedFilter(type, pos, side, channel, gating),
                        networks.maxTypes(pos, side));
            }
        }
        return moved;
    }

    /**
     * Distributes the goods of one source side to the targets (also used by wireless blocks).
     * <ul>
     * <li>1. nothing to give: record the attempt and return</li>
     * <li>2. run the routing cascade over the target groups</li>
     * <li>3. per target: skip same storage, unloaded chunks and sleeping targets, then move</li>
     * <li>4. record hits and misses</li>
     * </ul>
     *
     * @param mode         distribution mode of the source side
     * @param sourceFilter filter of the source side, reduced to the transport type
     * @param maxTypes     item types per target
     * @return units moved
     */
    static long distribute(ServerLevel level, LevelNetworks networks, TransportType type, BlockPos pos,
                           Direction side, int channel, Port source, BlockPos sourcePos, List<List<Target>> groups,
                           long budget, Map<Target, Port> destinations, DistributionMode mode,
                           ResourceFilter sourceFilter, int maxTypes) {
        long now = level.getGameTime();
        if (TransportType.ENERGY.equals(type)) {
            return distributeEnergy(level, networks, pos, side, channel, source, sourcePos, groups, budget,
                    destinations, now);
        }
        Predicate<String> giveFilter = sourceFilter.isEmpty() ? Port.ALL : sourceFilter::matches;
        if (!source.canGive(giveFilter)) {
            networks.noteTransfer(pos, side, channel, type, now, budget, 0);
            return 0;
        }
        // Items another hand-over put into this storage a moment ago stay there until their transit time has passed
        if (TransportType.ITEM.equals(type)) {
            long inTransit = LevelNetworks.get(level).inTransit(sourcePos, now);
            if (inTransit > 0) {
                long available = source.storedUnits() - inTransit;
                if (available <= 0) {
                    networks.noteTransfer(pos, side, channel, type, now, budget, 0);
                    long ready = LevelNetworks.get(level).nextReady(sourcePos, now);
                    if (ready > now) {
                        networks.noteRetry(pos, side, channel, ready);
                    }
                    return 0;
                }
                budget = Math.min(budget, available);
            }
        }

        Round round = new Round(level, networks, type, pos, side, channel, source, sourcePos, sourceFilter, giveFilter,
                maxTypes, now, destinations);
        long moved = Router.distributeGroups(budget, groups, round, mode, round, round);
        networks.noteTransfer(pos, side, channel, type, now, budget, moved);
        return moved;
    }

    /**
     * Energy of one source side to the receivers of the network (E183): no priority, no distribution mode. The amount
     * is split evenly; a receiver that takes less than its share leaves the rest to the others, like in Mekanism's
     * cables.
     */
    private static long distributeEnergy(ServerLevel level, LevelNetworks networks, BlockPos pos, Direction side,
                                         int channel, Port source, BlockPos sourcePos, List<List<Target>> groups,
                                         long budget, Map<Target, Port> destinations, long now) {
        TransportType type = TransportType.ENERGY;
        if (!source.canGive(Port.ALL)) {
            networks.noteTransfer(pos, side, channel, type, now, budget, 0);
            return 0;
        }
        List<Target> candidates = EnergyFlow.flatten(groups);
        int count = candidates.size();
        Target[] chosen = new Target[count];
        Port[] ports = new Port[count];
        long[] needs = new long[count];
        int used = 0;
        for (Target target : candidates) {
            long cap = EnergyFlow.cap(level, networks, pos, side, channel, target, sourcePos, now, budget);
            if (cap <= 0) {
                continue;
            }
            Port port = EnergyFlow.port(target, destinations);
            long need = port == null ? 0 : Math.min(cap, port.acceptable(cap));
            if (need <= 0) {
                networks.noteMiss(type, pos, side, channel, target, now);
                continue;
            }
            chosen[used] = target;
            ports[used] = port;
            needs[used] = need;
            used++;
        }
        long moved = 0;
        if (used > 0) {
            long[] shares = io.github.fishgames.vectrum.core.util.EnergySplit.split(budget,
                    java.util.Arrays.copyOf(needs, used));
            for (int i = 0; i < used && !RunLimit.expired(); i++) {
                if (shares[i] <= 0) {
                    continue;
                }
                long got = source.moveTo(ports[i], shares[i]);
                RunLimit.progress();
                if (got > 0) {
                    moved += got;
                    EnergyFlow.delivered(networks, type, pos, side, channel, chosen[i], now, got);
                }
            }
        }
        networks.noteTransfer(pos, side, channel, type, now, budget, moved);
        return moved;
    }

    /** State of one source side during a round; also the mover, pointer and fill level callbacks. */
    private static final class Round implements Router.Mover<Target>, Router.Pointer, ToDoubleFunction<Target> {
        private final ServerLevel level;
        private final LevelNetworks networks;
        private final TransportType type;
        private final BlockPos pos;
        private final Direction side;
        private final int channel;
        private final Port source;
        private final BlockPos sourcePos;
        private final ResourceFilter sourceFilter;
        private final Predicate<String> giveFilter;
        private final int maxTypes;
        private final long now;
        /** Ticks the goods of this round stay in their target before another hand-over may take them. */
        private final int hold;
        private final Map<Target, Port> destinations;
        /** Amount each target with its own quantity received in this round. */
        private Map<Target, Long> received;
        private boolean stopped;
        /** Item types moved to targets of higher priority than the current one (see {@link TypeLog}). */
        private final TypeLog earlier = new TypeLog();
        /** Item types moved to the targets of the priority that is being served, and that priority. */
        private TypeLog groupLog;
        private int groupPriority;

        Round(ServerLevel level, LevelNetworks networks, TransportType type, BlockPos pos, Direction side,
              int channel, Port source, BlockPos sourcePos, ResourceFilter sourceFilter, Predicate<String> giveFilter,
              int maxTypes, long now, Map<Target, Port> destinations) {
            this.level = level;
            this.networks = networks;
            this.type = type;
            this.pos = pos;
            this.side = side;
            this.channel = channel;
            this.source = source;
            this.sourcePos = sourcePos;
            this.sourceFilter = sourceFilter;
            this.giveFilter = giveFilter;
            this.maxTypes = maxTypes;
            this.now = now;
            this.hold = Math.max(1, networks.interval(type, pos, side, channel));
            this.destinations = destinations;
        }

        @Override
        public long move(Target target, long max) {
            if (stopped) {
                return 0;
            }
            ServerLevel targetLevel = target.level();
            if ((targetLevel == level && target.inventory().equals(sourcePos))
                    || !targetLevel.hasChunkAt(target.inventory())) {
                return 0;
            }
            if (WorkBudget.exhausted() || RunLimit.expired()) {
                stopped = true;
                return 0;
            }
            if (target.settings().redstone() != RedstoneMode.IGNORE
                    && !target.settings().redstone().allows(targetLevel.hasNeighborSignal(target.endpoint()))) {
                return 0;
            }
            if (networks.isSleeping(type, pos, side, channel, target, now)) {
                return 0;
            }
            // A push channel may limit what it takes per transfer and how often
            PortSettings own = target.settings();
            LevelNetworks targetNetworks = LevelNetworks.get(targetLevel);
            if (own.delay() > 0 && !targetNetworks.canReceive(target.endpoint(), target.side(), target.channel(), now)) {
                return 0;
            }
            if (own.quantity() > 0) {
                long taken = received == null ? 0 : received.getOrDefault(target, 0L);
                max = Math.min(max, own.quantity() - taken);
                if (max <= 0) {
                    return 0;
                }
            }
            Port destination = destination(target);
            if (destination == null) {
                return 0;
            }
            ResourceFilter targetFilter = target.filter();
            Predicate<String> filter = giveFilter;
            if (!targetFilter.isEmpty()) {
                filter = sourceFilter.isEmpty() ? targetFilter::matches
                        : id -> sourceFilter.matches(id) && targetFilter.matches(id);
                if (!source.canGive(filter)) {
                    return 0;
                }
            }
            // Types moved to higher priority targets of this round count against the limit of the lower ones
            TypeLog working = null;
            if (TransportType.ITEM.equals(type) && maxTypes < Integer.MAX_VALUE) {
                if (groupLog == null || own.priority() != groupPriority) {
                    if (groupLog != null) {
                        earlier.addFrom(groupLog, 0);
                    }
                    groupLog = new TypeLog();
                    groupPriority = own.priority();
                }
                working = earlier.copy();
            }
            long moved = source.moveTo(destination, max, filter, maxTypes, working);
            if (working != null) {
                groupLog.addFrom(working, earlier.size());
            }
            RunLimit.progress();
            if (moved == 0 && RunLimit.expired()) {
                // cut short, not refused
                stopped = true;
                return 0;
            }
            if (moved > 0) {
                if (own.quantity() > 0) {
                    if (received == null) {
                        received = new HashMap<>();
                    }
                    received.merge(target, moved, Long::sum);
                }
                if (own.delay() > 0) {
                    targetNetworks.noteReceiveRun(target.endpoint(), target.side(), target.channel(), now, own.delay());
                }
                if (TransportType.ITEM.equals(type)) {
                    targetNetworks.noteArrival(target.inventory(), moved, now, hold);
                    targetNetworks.wakeAround(target.inventory());
                }
                networks.noteHit(type, pos, side, channel, target);
                LevelNetworks.get(targetLevel).noteReceived(target.endpoint(), target.side(), target.channel(), type, now);
            } else {
                networks.noteMiss(type, pos, side, channel, target, now);
            }
            return moved;
        }

        @Override
        public int get() {
            return networks.pointer(pos, side, channel);
        }

        @Override
        public void set(int value) {
            networks.setPointer(pos, side, channel, value);
        }

        @Override
        public double applyAsDouble(Target target) {
            Port port = destination(target);
            return port == null ? 1.0 : port.fillLevel();
        }

        private Port destination(Target target) {
            Port port = destinations.get(target);
            if (port == null && !destinations.containsKey(target)) {
                port = target.level().hasChunkAt(target.inventory())
                        ? Ports.find(type, target.level(), target.inventory(), target.access())
                        : null;
                destinations.put(target, port);
            }
            return port;
        }
    }
}
