package io.github.fishgames.vectrum.world;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.block.Connection;
import io.github.fishgames.vectrum.block.CoderBlock;
import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.WirelessBlock;
import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.digital.CoderLinks;
import io.github.fishgames.vectrum.block.EndpointMode;
import io.github.fishgames.vectrum.core.network.BlockCoord;
import io.github.fishgames.vectrum.core.network.Network;
import io.github.fishgames.vectrum.core.network.NetworkGraph;
import io.github.fishgames.vectrum.core.network.NetworkRegistry;
import io.github.fishgames.vectrum.core.network.NodeInfo;
import io.github.fishgames.vectrum.core.network.NodeKind;
import io.github.fishgames.vectrum.core.routing.ChannelRole;
import io.github.fishgames.vectrum.core.routing.DistributionMode;
import io.github.fishgames.vectrum.core.routing.PortKey;
import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.routing.RedstoneMode;
import io.github.fishgames.vectrum.core.routing.PortSettingsTable;
import io.github.fishgames.vectrum.core.routing.ResourceFilter;
import io.github.fishgames.vectrum.core.routing.RoundRobinPointers;
import io.github.fishgames.vectrum.core.routing.Router;
import io.github.fishgames.vectrum.core.throughput.ThroughputLimits;
import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.core.upgrade.UpgradeTable;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.core.upgrade.Upgrades;
import io.github.fishgames.vectrum.core.util.SaturatedMath;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.logistics.Filters;
import io.github.fishgames.vectrum.logistics.Target;
import io.github.fishgames.vectrum.logistics.TransportDefaults;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-dimension network state ({@code data/vectrum_networks.dat}): node graphs per layer, endpoint modes, coder
 * wireless networks (held by {@link WirelessRegistry}), signal outputs, throughput limits, port settings, round-robin pointers, upgrades, target caches and
 * back-off state. Bridges the core ({@link NetworkGraph}) and Minecraft.
 * <ul>
 * <li>Caches are kept per layer and cleared when that layer changes; changes of the digital layer clear all layers.</li>
 * <li>Receiver lists of wireless transporters span dimensions; they are checked against {@link #stamp()}.</li>
 * </ul>
 */
public final class LevelNetworks extends SavedData {
    private static final String DATA_NAME = "vectrum_networks";
    private static final String TAG_LAYERS = "layers";
    /** Present once the save was written with the source as the default role (see {@link #keepTargetDefault}). */
    private static final String TAG_ROLE_DEFAULT = "roleDefault";
    /** Present once the stored throughput limits are manual ones only (see {@link #dropLegacyLimits}). */
    private static final String TAG_LIMITS_MANUAL = "limitsManual";
    private static final String TAG_ID = "id";
    private static final String TAG_POS = "pos";
    private static final String TAG_DATA = "data";
    private static final String TAG_PORTS = "ports";
    private static final String TAG_MODES = "modes";
    private static final String TAG_LIMITS = "limits";
    private static final String TAG_VALUES = "values";
    private static final String TAG_SETTINGS = "settings";
    private static final String TAG_POINTERS = "pointers";
    private static final String TAG_SIDE = "side";
    private static final String TAG_CHANNEL = "channel";
    private static final String TAG_ENABLED = "enabled";
    private static final String TAG_ROLE = "role";
    private static final String TAG_ACCESS = "access";
    private static final String TAG_QUANTITY = "quantity";
    private static final String TAG_DELAY = "delay";
    private static final String TAG_TYPE = "type";
    private static final String TAG_PRIORITY = "priority";
    private static final String TAG_MODE = "mode";
    private static final String TAG_REDSTONE = "redstone";
    private static final String TAG_NAME = "name";
    private static final String TAG_BLACKLIST = "blacklist";
    private static final String TAG_IDS = "ids";
    private static final String TAG_FILTER_ID = "id";
    private static final String TAG_FILTER_BLACK = "black";
    private static final String TAG_VALUE = "value";
    private static final String TAG_UPGRADES = "upgrades";
    /** Present once the stored upgrade counts use the layout with the performance tier (E181). */
    private static final String TAG_UPGRADES_TIERED = "upgradesTiered";
    /** Present once the energy sides that held the former "push and pull" role have been reset (E180). */
    private static final String TAG_ENERGY_ROLES = "energyRoles";
    private static final String TAG_COUNTS = "counts";
    private static final String TAG_SLOT = "slot";
    private static final String TAG_SEVERED = "severed";
    private static final byte UNSET_MODE = -1;
    private static final int ENDPOINT_FLAG = 0x40;
    private static final int MASK_BITS = 0x3F;
    /** Ticks a source may wait without a transfer before its interval grows. */
    private static final int IDLE_GRACE_TICKS = 30;
    /** Lifetime in ticks of an incomplete target list. */
    private static final long INCOMPLETE_LIFETIME = 20;
    private static final int SIDES = 6;
    private static final int CHANNELS = PortKey.CHANNELS;
    private static final int PORTS = PortKey.PER_BLOCK;

    /** Which upgrades unlock which settings of a port. */
    public enum Gating {
        /** Nothing is locked (universal pipe, wireless transporter). */
        FREE,
        /** Filter, redstone, distribution mode and access side need the smart upgrade (channel cables). */
        CHANNEL
    }

    private static final Map<ResourceKey<Level>, String> DIMENSION_NAMES = new ConcurrentHashMap<>();
    /** Dimension name for the factory methods of {@link #get}. */
    private static String requestedDimension;
    /** Counter of changes that can alter wireless receiver lists; shared by all dimensions. */
    private static long stamp;

    private String dimension;
    private final NetworkRegistry registry = new NetworkRegistry();
    /** Roles of the port sides of saves that kept them apart from the settings; moved into the settings on load. */
    private final Map<Long, EndpointMode[]> legacyModes = new HashMap<>();


    /** Manually severed link sides, as a bit mask (non-zero only). Key: BlockPos.asLong(). */
    private final Map<Long, Integer> severed = new HashMap<>();

    /** Current redstone outputs (non-zero only, not persisted). Key: BlockPos.asLong(). */
    private final Map<Long, Integer> signalOutputs = new HashMap<>();

    /** Manually set throughput limits per layer (key: layer id). */
    private final Map<String, ThroughputLimits> limits = new HashMap<>();

    /** Port side settings (priority, distribution mode, filter); non-default only. */
    private final PortSettingsTable settings = new PortSettingsTable();
    /** Upgrades per block (blocks with at least one upgrade). */
    private final UpgradeTable upgrades = new UpgradeTable();
    /** Round-robin pointer per source side. */
    private final RoundRobinPointers pointers = new RoundRobinPointers();

    /** Cached target list with expiry tick. */
    private static final class CachedTargets {
        final List<Target> targets;
        final long validUntil;
        /** {@link #stamp} the list was built at; relevant when it contains wireless receivers. */
        final long builtAt;
        final boolean wireless;
        private List<List<Target>> groups;

        CachedTargets(List<Target> targets, long validUntil, long builtAt, boolean wireless) {
            this.targets = targets;
            this.validUntil = validUntil;
            this.builtAt = builtAt;
            this.wireless = wireless;
        }

        /** Targets grouped by priority, highest first. */
        List<List<Target>> groups() {
            List<List<Target>> result = groups;
            if (result == null) {
                result = Router.groupByPriority(targets, target -> target.settings().priority());
                groups = result;
            }
            return result;
        }

        boolean valid(long now) {
            return now < validUntil && (!wireless || builtAt == stamp);
        }
    }

    /** Back-off state of one target: refusals in a row and wait-until tick. */
    private static final class Sleep {
        int failures;
        long until;
    }

    /** Last transfer, last delivery and rate window of a port side. */
    private static final class Flow {
        long tick = -1;
        long budget;
        long moved;
        long windowStart;
        long windowMoved;
        double rate;
        long received = -1;
    }

    /** Caches and run-time state of one layer; cleared when the layer changes. */
    private static final class LayerState {
        /** Target lists by network id: own, with coder partners, and with wireless receivers. */
        final Long2ObjectOpenHashMap<CachedTargets> own = new Long2ObjectOpenHashMap<>();
        final Long2ObjectOpenHashMap<CachedTargets> coupled = new Long2ObjectOpenHashMap<>();
        final Long2ObjectOpenHashMap<CachedTargets> full = new Long2ObjectOpenHashMap<>();
        /** Back-off per source block and side, by target. */
        final Long2ObjectOpenHashMap<Map<Target, Sleep>[]> sleep = new Long2ObjectOpenHashMap<>();
        /** Flow records per block and side; kept when the layer changes. */
        final Long2ObjectOpenHashMap<Flow[]> flows = new Long2ObjectOpenHashMap<>();

        void clear() {
            own.clear();
            coupled.clear();
            full.clear();
            sleep.clear();
        }
    }

    /** Values derived from the stored data of a block, valid until the block changes. */
    private static final class SourceInfo {
        /** Upgrades per slot: the six sides, then the block itself ({@link UpgradeTable#BLOCK}). */
        final Upgrades[] upgrades = new Upgrades[UpgradeTable.SLOTS];
        /** Ticks between two transfers, per side. */
        final int[] interval = new int[SIDES];
        /** Item types per transfer, per side. */
        final int[] maxTypes = new int[SIDES];
        /** Game time from which a channel may transfer again, by side and channel; not saved. */
        final long[] due = new long[PORTS];
        /** Game time at which goods held back by their transit time are ready, by side and channel; 0 when none. */
        final long[] retry = new long[PORTS];
        /** Earliest pending value of {@link #retry}; 0 when none. */
        long retryAt;
        /** Game time from which a push channel may receive again, by side and channel; not saved. */
        final long[] receiveDue = new long[PORTS];
        /** Settings with the unlocks applied, by {@link Gating} and side and channel. */
        final PortSettings[][] effective = new PortSettings[Gating.values().length][PORTS];
        /** Filters reduced to one transport type, by type id, {@link Gating} and side and channel. */
        Map<String, ResourceFilter[]> typed;

        /** Wireless transporters have no throughput upgrades: the wireless interval and unlimited item types. */
        void wireless() {
            for (int side = 0; side < SIDES; side++) {
                interval[side] = VectrumConfig.get().wirelessInterval();
                maxTypes[side] = Integer.MAX_VALUE;
            }
            unlimited = true;
        }

        /** Whether the block is a wireless transporter. */
        boolean unlimited;

        SourceInfo(UpgradeTable table, BlockCoord coord) {
            for (int slot = 0; slot < UpgradeTable.SLOTS; slot++) {
                upgrades[slot] = table.get(coord, slot);
            }
            for (int side = 0; side < SIDES; side++) {
                interval[side] = UpgradeEffects.interval(upgrades[side]);
                maxTypes[side] = UpgradeEffects.maxTypes(upgrades[side]);
            }
        }
    }

    private final Map<String, LayerState> layerStates = new HashMap<>();
    private final Long2ObjectOpenHashMap<SourceInfo> sources = new Long2ObjectOpenHashMap<>();
    /** Waiting state of the source blocks that have moved nothing for a while. */
    private final Long2ObjectOpenHashMap<Idle> idle = new Long2ObjectOpenHashMap<>();
    /** Goods that arrived in a storage and are not yet ready to be taken on: (amount, ready tick) per storage. */
    private final Long2ObjectOpenHashMap<ArrayDeque<long[]>> arrivals = new Long2ObjectOpenHashMap<>();
    /** Port sides with a storage as last seen by the block, per block that watches them. */
    private final Long2IntOpenHashMap portMasks = new Long2IntOpenHashMap();
    /** Tick of the last state check, per source block. */
    private final Long2LongOpenHashMap refreshed = new Long2LongOpenHashMap();

    private LevelNetworks() {
        refreshed.defaultReturnValue(Long.MIN_VALUE / 2);
        portMasks.defaultReturnValue(-1);
    }

    public static LevelNetworks get(ServerLevel level) {
        ResourceKey<Level> key = level.dimension();
        String name = DIMENSION_NAMES.get(key);
        if (name == null) {
            name = key.location().toString();
            DIMENSION_NAMES.put(key, name);
        }
        requestedDimension = name;
        //? if >=1.21 {
        /*return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(LevelNetworks::create,
                LevelNetworks::fromTag, net.minecraft.util.datafix.DataFixTypes.LEVEL), DATA_NAME);
        *///?} else {
        return level.getDataStorage().computeIfAbsent(LevelNetworks::fromTag, LevelNetworks::create, DATA_NAME);
        //?}
    }

    //? if >=1.21 {
    /*private static LevelNetworks fromTag(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        return fromTag(tag);
    }
    *///?}

    private static LevelNetworks create() {
        LevelNetworks networks = new LevelNetworks();
        networks.dimension = requestedDimension;
        return networks;
    }

    private static LevelNetworks fromTag(CompoundTag tag) {
        return load(requestedDimension, tag);
    }

    /** Counter that changes whenever a wireless receiver list may have become outdated. */
    public static long stamp() {
        return stamp;
    }

    /** Marks all wireless receiver lists as outdated. */
    public static void touchWireless() {
        stamp++;
    }

    private LayerState layer(String id) {
        return layerStates.computeIfAbsent(id, key -> new LayerState());
    }

    // Nodes

    public BlockCoord coord(BlockPos pos) {
        return new BlockCoord(dimension, pos.getX(), pos.getY(), pos.getZ());
    }

    /** Adds the node or updates its kind and open sides; always clears the caches of the layer. */
    public void put(TransportType type, BlockPos pos, NodeKind kind, int sideMask) {
        NetworkGraph graph = registry.graph(type.id());
        BlockCoord coord = coord(pos);
        if (graph.contains(coord)) {
            graph.setSides(coord, sideMask);
            graph.setKind(coord, kind);
        } else {
            graph.add(coord, kind, sideMask);
        }
        changedLayer(type.id());
    }

    /** Whether the node is already registered with this kind and side mask. */
    public boolean matches(TransportType type, BlockPos pos, NodeKind kind, int sideMask) {
        NodeInfo info = registry.graph(type.id()).info(coord(pos));
        return info != null && info.kind() == kind && info.sideMask() == (sideMask & MASK_BITS);
    }

    /** Enabled link sides of the registered node, or 0 when unregistered. */
    public int sideMask(TransportType type, BlockPos pos) {
        NodeInfo info = registry.graph(type.id()).info(coord(pos));
        return info == null ? 0 : info.sideMask();
    }

    public boolean isRegistered(TransportType type, BlockPos pos) {
        return registry.graph(type.id()).contains(coord(pos));
    }

    public void remove(TransportType type, BlockPos pos) {
        if (registry.graph(type.id()).remove(coord(pos))) {
            changedLayer(type.id());
        }
    }

    // Port side roles

    /**
     * Role of one channel: {@link EndpointMode#OFF} when it is switched off or not unlocked, otherwise its chosen role
     * or {@code defaultRole}.
     */
    public EndpointMode channelRole(BlockPos pos, Direction side, int channel, EndpointMode defaultRole) {
        if (channel >= UpgradeEffects.channels(upgrades(pos, side))) {
            return EndpointMode.OFF;
        }
        return roleOf(settings(pos, side, channel), channel, defaultRole);
    }

    /**
     * Role of one channel that carries {@code type}: as {@link #channelRole(BlockPos, Direction, int, EndpointMode)},
     * the default role is only asked for when the channel has no chosen role (it can cost a look at the neighbour).
     */
    public EndpointMode channelRole(io.github.fishgames.vectrum.block.ChannelBlock block, Level level, BlockPos pos,
                                    Direction side, int channel, TransportType type) {
        if (channel >= UpgradeEffects.channels(upgrades(pos, side))) {
            return EndpointMode.OFF;
        }
        PortSettings stored = settings(pos, side, channel);
        if (!stored.enabled(channel)) {
            return EndpointMode.OFF;
        }
        return switch (stored.role()) {
            case PULL -> EndpointMode.SOURCE;
            case PUSH -> EndpointMode.TARGET;
            case DEFAULT -> block.defaultMode(level, pos, side, type);
        };
    }

    private static EndpointMode roleOf(PortSettings stored, int channel, EndpointMode defaultRole) {
        if (!stored.enabled(channel)) {
            return EndpointMode.OFF;
        }
        return switch (stored.role()) {
            case PULL -> EndpointMode.SOURCE;
            case PUSH -> EndpointMode.TARGET;
            case DEFAULT -> defaultRole;
        };
    }

    /**
     * Role of the side as the block shows it: pull when any channel pulls, otherwise push when any pushes, otherwise
     * off.
     */
    public EndpointMode sideMode(BlockPos pos, Direction side, EndpointMode defaultRole) {
        return sideModeBy(pos, side, channel -> defaultRole);
    }

    /** As {@link #sideMode(BlockPos, Direction, EndpointMode)}, with the default role depending on the channel. */
    public EndpointMode sideModeBy(BlockPos pos, Direction side, java.util.function.IntFunction<EndpointMode> defaults) {
        BlockCoord coord = coord(pos);
        int sideIndex = side.get3DDataValue();
        if (!settings.hasSide(coord, sideIndex)) {
            return defaults.apply(0);
        }
        int count = UpgradeEffects.channels(upgrades(pos, side));
        boolean push = false;
        for (int channel = 0; channel < count; channel++) {
            EndpointMode role = roleOf(settings.get(new PortKey(coord,
                    io.github.fishgames.vectrum.core.network.Direction.VALUES[sideIndex], channel)), channel,
                    defaults.apply(channel));
            if (role == EndpointMode.SOURCE) {
                return EndpointMode.SOURCE;
            }
            push |= role == EndpointMode.TARGET;
        }
        return push ? EndpointMode.TARGET : EndpointMode.OFF;
    }

    /** Sets the role of channel 0: off switches it off, pull and push choose the role and switch it on. */
    public void setMode(BlockPos pos, Direction side, EndpointMode mode) {
        PortSettings current = settings(pos, side, 0);
        PortSettings updated = switch (mode) {
            case OFF -> current.withEnabled(false, 0);
            case SOURCE -> current.withEnabled(true, 0).withRole(ChannelRole.PULL);
            case TARGET -> current.withEnabled(true, 0).withRole(ChannelRole.PUSH);
        };
        setSettings(pos, side, 0, updated);
    }

    // Coder networks

    /** Drops every cached coupling of this dimension; called when the wireless networks of a coder change. */
    public void coderNetworksChanged() {
        changedAll();
    }

    // Manually severed link sides

    /** Whether this side was manually severed from its neighbour with the wrench. */
    public boolean isSevered(BlockPos pos, Direction side) {
        int mask = severed.getOrDefault(pos.asLong(), 0);
        return (mask & (1 << side.get3DDataValue())) != 0;
    }

    public void setSevered(BlockPos pos, Direction side, boolean value) {
        long key = pos.asLong();
        int mask = severed.getOrDefault(key, 0);
        int bit = 1 << side.get3DDataValue();
        int updated = value ? (mask | bit) : (mask & ~bit);
        if (updated == mask) {
            return;
        }
        if (updated == 0) {
            severed.remove(key);
        } else {
            severed.put(key, updated);
        }
        changedAt(pos);
    }

    /** Removes all severed sides of a block. */
    public void clearSevered(BlockPos pos) {
        if (severed.remove(pos.asLong()) != null) {
            changedAt(pos);
        }
    }

    // Redstone outputs

    /** Current output signal strength of this block (0 to 15). */
    public int signalOutput(BlockPos pos) {
        return signalOutputs.getOrDefault(pos.asLong(), 0);
    }

    /** @return {@code true} when the value changed */
    public boolean setSignalOutput(BlockPos pos, int strength) {
        int before = signalOutput(pos);
        if (strength <= 0) {
            signalOutputs.remove(pos.asLong());
        } else {
            signalOutputs.put(pos.asLong(), strength);
        }
        return before != Math.max(0, strength);
    }

    // Port side settings

    private PortKey key(BlockPos pos, Direction side) {
        return new PortKey(coord(pos), io.github.fishgames.vectrum.core.network.Direction.VALUES[side.get3DDataValue()]);
    }

    private PortKey key(BlockPos pos, Direction side, int channel) {
        return new PortKey(coord(pos), io.github.fishgames.vectrum.core.network.Direction.VALUES[side.get3DDataValue()],
                channel);
    }

    /** Settings of channel 0 of this side. */
    public PortSettings settings(BlockPos pos, Direction side) {
        return settings.get(key(pos, side));
    }

    /** Settings of one channel of this side. */
    public PortSettings settings(BlockPos pos, Direction side, int channel) {
        return settings.get(key(pos, side, channel));
    }

    public void setSettings(BlockPos pos, Direction side, PortSettings value) {
        setSettings(pos, side, 0, value);
    }

    public void setSettings(BlockPos pos, Direction side, int channel, PortSettings value) {
        if (settings.set(key(pos, side, channel), value)) {
            changedAt(pos);
        }
    }

    /** Round-robin pointer of channel 0 of this source side. */
    public int pointer(BlockPos pos, Direction side) {
        return pointers.get(key(pos, side));
    }

    public int pointer(BlockPos pos, Direction side, int channel) {
        return pointers.get(key(pos, side, channel));
    }

    /** Stores the pointer; it is written with the next save caused by any other change. */
    public void setPointer(BlockPos pos, Direction side, int value) {
        pointers.set(key(pos, side), value);
    }

    public void setPointer(BlockPos pos, Direction side, int channel, int value) {
        pointers.set(key(pos, side, channel), value);
    }

    /** Removes settings, round-robin pointers and run-time records of a block. */
    public void clearSettings(BlockPos pos) {
        forget(pos);
        BlockCoord coord = coord(pos);
        boolean removedSettings = settings.clear(coord);
        boolean removedPointers = pointers.clear(coord);
        if (removedSettings) {
            changedAt(pos);
        } else if (removedPointers) {
            setDirty();
        }
    }

    // Upgrades

    /** Upgrades of one port side of a cable. */
    public Upgrades upgrades(BlockPos pos, Direction side) {
        return source(pos).upgrades[side.get3DDataValue()];
    }

    /** Upgrades of a device that has no sides of its own (wireless transporter). */
    public Upgrades blockUpgrades(BlockPos pos) {
        return source(pos).upgrades[UpgradeTable.BLOCK];
    }

    /** Sets the upgrades of a port side and clears what depends on them. */
    public void setUpgrades(BlockPos pos, Direction side, Upgrades value) {
        if (upgrades.set(coord(pos), side.get3DDataValue(), value)) {
            changedAt(pos);
        }
    }

    /** Sets the upgrades of a device that has no sides of its own. */
    public void setBlockUpgrades(BlockPos pos, Upgrades value) {
        if (upgrades.set(coord(pos), UpgradeTable.BLOCK, value)) {
            changedAt(pos);
        }
    }

    /**
     * Removes all upgrades of a block, sides and block alike.
     *
     * @return the total count per type in {@link UpgradeType} order
     */
    public int[] takeUpgrades(BlockPos pos) {
        int[] taken = upgrades.take(coord(pos));
        for (int count : taken) {
            if (count > 0) {
                changedAt(pos);
                break;
            }
        }
        return taken;
    }

    /** Positions of wireless transporters: no throughput limit, no item type limit, the wireless interval. */
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet wirelessBlocks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

    /** Tells the store that the block at {@code pos} is a wireless transporter (not saved; the block says so again). */
    public void markWireless(BlockPos pos) {
        if (wirelessBlocks.add(pos.asLong())) {
            sources.remove(pos.asLong());
        }
    }

    /** The block at {@code pos} is no wireless transporter any more. */
    public void unmarkWireless(BlockPos pos) {
        if (wirelessBlocks.remove(pos.asLong())) {
            sources.remove(pos.asLong());
        }
    }

    /** Positions of universal pipes: they move only half of the amount a single-type cable of the same upgrades moves. */
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet universalBlocks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

    /**
     * Tells the store whether the block at {@code pos} is a universal pipe (not saved; the block says so again when it
     * is placed, when it ticks and when its screen opens).
     */
    public void setUniversal(BlockPos pos, boolean universal) {
        if (universal ? universalBlocks.add(pos.asLong()) : universalBlocks.remove(pos.asLong())) {
            sources.remove(pos.asLong());
        }
    }

    private SourceInfo source(BlockPos pos) {
        long key = pos.asLong();
        SourceInfo info = sources.get(key);
        if (info == null) {
            info = new SourceInfo(upgrades, coord(pos));
            if (wirelessBlocks.contains(key)) {
                info.wireless();
            }
            sources.put(key, info);
        }
        return info;
    }

    /** Ticks between two transfers of this source side, as its upgrades allow. */
    public int interval(BlockPos pos, Direction side) {
        return source(pos).interval[side.get3DDataValue()];
    }

    /** Ticks between two transfers of a channel: its chosen delay, but not faster than the upgrades allow. */
    public int interval(BlockPos pos, Direction side, int channel) {
        int allowed = interval(pos, side);
        int chosen = settings(pos, side, channel).delay();
        return Math.max(allowed, chosen);
    }

    /**
     * Ticks between two transfers of a channel that carries {@code type}: energy moves every tick (E183), apart from
     * the wireless transporter, which keeps its own interval; the chosen delay of the channel still applies.
     */
    public int interval(TransportType type, BlockPos pos, Direction side, int channel) {
        SourceInfo info = source(pos);
        int allowed = TransportType.ENERGY.equals(type) && !info.unlimited ? 1 : info.interval[side.get3DDataValue()];
        return Math.max(allowed, settings(pos, side, channel).delay());
    }

    /** Maximum item types per transfer to one target, for this source side. */
    public int maxTypes(BlockPos pos, Direction side) {
        return source(pos).maxTypes[side.get3DDataValue()];
    }

    /** Whether channel 0 of the side may transfer at {@code now}; every side may after a change at its block. */
    public boolean sideDue(BlockPos pos, Direction side, long now) {
        return sideDue(pos, side, 0, now);
    }

    public boolean sideDue(BlockPos pos, Direction side, int channel, long now) {
        return now >= source(pos).due[PortKey.index(side.get3DDataValue(), channel)];
    }

    /** Whether a push channel may receive at {@code now}, given its own delay. */
    public boolean canReceive(BlockPos pos, Direction side, int channel, long now) {
        return now >= source(pos).receiveDue[PortKey.index(side.get3DDataValue(), channel)];
    }

    /** A push channel received at {@code now}: it waits {@code delay} ticks before it receives again. */
    public void noteReceiveRun(BlockPos pos, Direction side, int channel, long now, int delay) {
        source(pos).receiveDue[PortKey.index(side.get3DDataValue(), channel)] = now + delay;
    }

    /** Marks channel 0 of the side as transferred at {@code now}: it waits for its own interval. */
    public void noteSideRun(BlockPos pos, Direction side, long now) {
        noteSideRun(pos, side, 0, now);
    }

    public void noteSideRun(BlockPos pos, Direction side, int channel, long now) {
        noteSideRun(null, pos, side, channel, now);
    }

    /** As {@link #noteSideRun(BlockPos, Direction, int, long)}, for a channel that carries {@code type}. */
    public void noteSideRun(TransportType type, BlockPos pos, Direction side, int channel, long now) {
        SourceInfo info = source(pos);
        int index = PortKey.index(side.get3DDataValue(), channel);
        long next = now + (type == null ? interval(pos, side, channel) : interval(type, pos, side, channel));
        // A channel whose goods were held back by their transit time comes back as soon as they are ready
        long retry = info.retry[index];
        if (retry > now && retry < next) {
            next = retry;
        }
        info.retry[index] = 0;
        info.due[index] = next;
    }

    /** The goods in the storage of this channel are ready at {@code at}: the channel tries again then. */
    public void noteRetry(BlockPos pos, Direction side, int channel, long at) {
        SourceInfo info = source(pos);
        info.retry[PortKey.index(side.get3DDataValue(), channel)] = at;
        if (info.retryAt == 0 || at < info.retryAt) {
            info.retryAt = at;
        }
    }

    /** Ticks until a channel of the block should try again because held goods become ready, or 0 when none. */
    public int takeRetry(BlockPos pos, long now) {
        SourceInfo info = sources.get(pos.asLong());
        if (info == null || info.retryAt == 0) {
            return 0;
        }
        long at = info.retryAt;
        info.retryAt = 0;
        return at > now ? (int) Math.min(at - now, Integer.MAX_VALUE) : 0;
    }

    /** Effective settings of channel 0 of a block whose settings need no upgrade (universal pipe, wireless transporter). */
    public PortSettings effectiveSettings(BlockPos pos, Direction side) {
        return effectiveSettings(pos, side, 0, Gating.FREE);
    }

    /** Settings of one channel with the unlocks of {@code gating} applied. */
    public PortSettings effectiveSettings(BlockPos pos, Direction side, int channel, Gating gating) {
        SourceInfo info = source(pos);
        PortSettings[] cache = info.effective[gating.ordinal()];
        int index = PortKey.index(side.get3DDataValue(), channel);
        PortSettings result = cache[index];
        if (result == null) {
            result = computeSettings(info, pos, side, channel, gating);
            cache[index] = result;
        }
        return result;
    }

    /**
     * Filter of this channel reduced to the entries of {@code type}; {@link ResourceFilter#NONE} when nothing is
     * filtered.
     */
    public ResourceFilter typedFilter(TransportType type, BlockPos pos, Direction side) {
        return typedFilter(type, pos, side, 0, Gating.FREE);
    }

    public ResourceFilter typedFilter(TransportType type, BlockPos pos, Direction side, int channel, Gating gating) {
        ResourceFilter filter = effectiveSettings(pos, side, channel, gating).filter();
        if (filter.isEmpty()) {
            return filter;
        }
        SourceInfo info = source(pos);
        if (info.typed == null) {
            info.typed = new HashMap<>();
        }
        ResourceFilter[] cache = info.typed.computeIfAbsent(type.id(),
                id -> new ResourceFilter[Gating.values().length * PORTS]);
        int index = gating.ordinal() * PORTS + PortKey.index(side.get3DDataValue(), channel);
        ResourceFilter result = cache[index];
        if (result == null) {
            result = Filters.forType(type, filter);
            cache[index] = result;
        }
        return result;
    }

    private PortSettings computeSettings(SourceInfo info, BlockPos pos, Direction side, int channel, Gating gating) {
        PortSettings stored = settings(pos, side, channel);
        if (stored.isDefault() || gating == Gating.FREE) {
            return stored;
        }
        PortSettings effective = stored;
        Upgrades own = info.upgrades[side.get3DDataValue()];
        if (gating == Gating.CHANNEL) {
            if (!UpgradeEffects.smartUnlocked(own)) {
                effective = effective.withFilter(ResourceFilter.NONE).withRedstone(RedstoneMode.IGNORE)
                        .withMode(DistributionMode.DEFAULT).withAccess(PortSettings.AUTO_ACCESS).withPriority(0);
            }
            return effective;
        }
        return effective;
    }

    // Source timing

    /**
     * Records the outcome of a run of a source block. After {@value #IDLE_GRACE_TICKS} ticks without a transfer the
     * block skips its runs for half the idle time so far, at most the configured idle maximum. The tick of the block
     * itself keeps its regular interval, so that a wake-up is noticed at the next regular tick.
     *
     * @return ticks until the next tick of the block, always {@code interval}
     */
    public int nextDelay(BlockPos pos, boolean transferred, int interval, long now) {
        return nextDelay(pos, transferred, interval, now, false);
    }

    /**
     * As {@link #nextDelay(BlockPos, boolean, int, long)}; {@code energy}: the block is an energy cable, which waits at
     * most half as long (E183).
     */
    public int nextDelay(BlockPos pos, boolean transferred, int interval, long now, boolean energy) {
        long key = pos.asLong();
        if (transferred) {
            if (!idle.isEmpty()) {
                idle.remove(key);
            }
            return interval;
        }
        int max = VectrumConfig.get().idleIntervalMax();
        if (energy) {
            max /= 2;
        }
        if (max <= interval) {
            return interval;
        }
        Idle state = idle.get(key);
        if (state == null) {
            state = new Idle();
            idle.put(key, state);
        }
        int wait = state.ticks < IDLE_GRACE_TICKS ? interval : Math.min(max, Math.max(interval, state.ticks / 2));
        state.ticks = Math.min(state.ticks + wait, 1 << 20);
        state.until = now + wait;
        state.step = interval;
        return interval;
    }

    /** Ticks to wait before the next tick when the source block skips this one, or 0 when it runs. */
    public int restTicks(BlockPos pos, long now) {
        if (idle.isEmpty()) {
            return 0;
        }
        Idle state = idle.get(pos.asLong());
        return state != null && now < state.until ? Math.max(1, state.step) : 0;
    }

    /** Ends the waiting phase of an idle source block. */
    public void wakeIdle(BlockPos pos) {
        if (!idle.isEmpty()) {
            idle.remove(pos.asLong());
        }
    }

    /** Ends the waiting phase of the blocks around a storage that received goods. */
    public void wakeAround(BlockPos storage) {
        if (idle.isEmpty()) {
            return;
        }
        for (Direction direction : Direction.values()) {
            idle.remove(storage.relative(direction).asLong());
        }
    }

    /** Records goods that arrived in a storage by transport: the next hand-over may take them after {@code hold}. */
    public void noteArrival(BlockPos storage, long amount, long now, int hold) {
        long key = storage.asLong();
        ArrayDeque<long[]> queue = arrivals.get(key);
        if (queue == null) {
            queue = new ArrayDeque<>(2);
            arrivals.put(key, queue);
        }
        while (!queue.isEmpty() && queue.peekFirst()[1] <= now) {
            queue.pollFirst();
        }
        long[] last = queue.peekLast();
        if (last != null && last[1] == now + hold) {
            last[0] += amount;
        } else {
            queue.addLast(new long[]{amount, now + hold});
        }
    }

    /** Tick at which the goods that arrived in a storage and are not ready yet become ready; 0 when there are none. */
    public long nextReady(BlockPos storage, long now) {
        ArrayDeque<long[]> queue = arrivals.get(storage.asLong());
        if (queue == null) {
            return 0;
        }
        for (long[] entry : queue) {
            if (entry[1] > now) {
                return entry[1];
            }
        }
        return 0;
    }

    /** Units in the storage that arrived by transport and are not ready yet. */
    public long inTransit(BlockPos storage, long now) {
        if (arrivals.isEmpty()) {
            return 0;
        }
        long key = storage.asLong();
        ArrayDeque<long[]> queue = arrivals.get(key);
        if (queue == null) {
            return 0;
        }
        long total = 0;
        for (java.util.Iterator<long[]> it = queue.iterator(); it.hasNext(); ) {
            long[] entry = it.next();
            if (entry[1] <= now) {
                it.remove();
            } else {
                total += entry[0];
            }
        }
        if (queue.isEmpty()) {
            arrivals.remove(key);
        }
        return total;
    }

    /** Whether the block state is due for a check; starts the next period when it is. */
    public boolean refreshDue(BlockPos pos, long now) {
        int period = VectrumConfig.get().refreshInterval();
        if (period <= 0) {
            return true;
        }
        long key = pos.asLong();
        if (now - refreshed.get(key) < period) {
            return false;
        }
        refreshed.put(key, now);
        return true;
    }

    /**
     * Records which port sides of the block have a storage; a change clears the caches of the block's layers.
     *
     * @param mask one bit per type and side that has a storage
     */
    public void notePorts(BlockPos pos, int mask) {
        long key = pos.asLong();
        int before = portMasks.put(key, mask);
        if (before != mask) {
            changedAt(pos);
        }
    }

    /** Records a state check of the block. */
    public void noteRefreshed(BlockPos pos, long now) {
        refreshed.put(pos.asLong(), now);
    }

    // Target back-off

    /** Whether the target is currently backed off for this source side. */
    @SuppressWarnings("unchecked")
    public boolean isSleeping(TransportType type, BlockPos source, Direction sourceSide, Target target, long now) {
        return isSleeping(type, source, sourceSide, 0, target, now);
    }

    @SuppressWarnings("unchecked")
    public boolean isSleeping(TransportType type, BlockPos source, Direction sourceSide, int channel, Target target,
                              long now) {
        LayerState state = layerStates.get(type.id());
        if (state == null || state.sleep.isEmpty()) {
            return false;
        }
        Map<Target, Sleep>[] sides = state.sleep.get(source.asLong());
        if (sides == null) {
            return false;
        }
        Map<Target, Sleep> map = sides[PortKey.index(sourceSide.get3DDataValue(), channel)];
        if (map == null) {
            return false;
        }
        Sleep entry = map.get(target);
        return entry != null && now < entry.until;
    }

    /** Records a refusal: the target waits for the configured pause of its refusal count. */
    @SuppressWarnings("unchecked")
    public void noteMiss(TransportType type, BlockPos source, Direction sourceSide, Target target, long now) {
        noteMiss(type, source, sourceSide, 0, target, now);
    }

    @SuppressWarnings("unchecked")
    public void noteMiss(TransportType type, BlockPos source, Direction sourceSide, int channel, Target target,
                         long now) {
        LayerState state = layer(type.id());
        long key = source.asLong();
        Map<Target, Sleep>[] sides = state.sleep.get(key);
        if (sides == null) {
            sides = new Map[PORTS];
            state.sleep.put(key, sides);
        }
        int index = PortKey.index(sourceSide.get3DDataValue(), channel);
        Map<Target, Sleep> map = sides[index];
        if (map == null) {
            map = new HashMap<>();
            sides[index] = map;
        }
        Sleep entry = map.get(target);
        if (entry == null) {
            entry = new Sleep();
            map.put(target, entry);
        }
        entry.failures = Math.min(entry.failures + 1, 1 << 20);
        entry.until = now + VectrumConfig.get().targetPause(entry.failures);
    }

    /** Records a delivery: clears the back-off of the target. */
    @SuppressWarnings("unchecked")
    public void noteHit(TransportType type, BlockPos source, Direction sourceSide, Target target) {
        noteHit(type, source, sourceSide, 0, target);
    }

    @SuppressWarnings("unchecked")
    public void noteHit(TransportType type, BlockPos source, Direction sourceSide, int channel, Target target) {
        LayerState state = layerStates.get(type.id());
        if (state == null || state.sleep.isEmpty()) {
            return;
        }
        Map<Target, Sleep>[] sides = state.sleep.get(source.asLong());
        if (sides == null) {
            return;
        }
        Map<Target, Sleep> map = sides[PortKey.index(sourceSide.get3DDataValue(), channel)];
        if (map != null && !map.isEmpty()) {
            map.remove(target);
        }
    }

    // Flow records

    /**
     * Last transfer of a source side.
     *
     * @param tick        game tick of the transfer
     * @param budget      throughput limit of the transfer
     * @param moved       units moved
     * @param rate        units per second over the last full window
     */
    public record TransferRecord(long tick, long budget, long moved, long windowStart, long windowMoved, double rate) {
    }

    /** Length of a rate window in ticks. */
    private static final long RATE_WINDOW = 100;
    /** Ticks after which a rate counts as zero. */
    private static final long RATE_EXPIRY = 200;

    private Flow flow(TransportType type, BlockPos pos, Direction side, int channel, boolean create) {
        LayerState state = create ? layer(type.id()) : layerStates.get(type.id());
        if (state == null) {
            return null;
        }
        long key = pos.asLong();
        Flow[] sides = state.flows.get(key);
        if (sides == null) {
            if (!create) {
                return null;
            }
            sides = new Flow[PORTS];
            state.flows.put(key, sides);
        }
        int index = PortKey.index(side.get3DDataValue(), channel);
        Flow flow = sides[index];
        if (flow == null && create) {
            flow = new Flow();
            sides[index] = flow;
        }
        return flow;
    }

    /** Records a transfer attempt of a source side. */
    public void noteTransfer(BlockPos pos, Direction side, TransportType type, long now, long budget, long moved) {
        noteTransfer(pos, side, 0, type, now, budget, moved);
    }

    public void noteTransfer(BlockPos pos, Direction side, int channel, TransportType type, long now, long budget,
                             long moved) {
        Flow flow = flow(type, pos, side, channel, true);
        if (flow.tick < 0) {
            flow.windowStart = now;
        }
        if (now - flow.windowStart >= RATE_WINDOW) {
            flow.rate = flow.windowMoved * 20.0 / (now - flow.windowStart);
            flow.windowStart = now;
            flow.windowMoved = 0;
        }
        flow.tick = now;
        flow.budget = budget;
        flow.moved = moved;
        flow.windowMoved += moved;
    }

    /** Last transfer of a source side, or {@code null}. */
    public TransferRecord lastTransfer(BlockPos pos, Direction side, TransportType type) {
        return lastTransfer(pos, side, 0, type);
    }

    public TransferRecord lastTransfer(BlockPos pos, Direction side, int channel, TransportType type) {
        Flow flow = flow(type, pos, side, channel, false);
        if (flow == null || flow.tick < 0) {
            return null;
        }
        return new TransferRecord(flow.tick, flow.budget, flow.moved, flow.windowStart, flow.windowMoved, flow.rate);
    }

    /** Units per second moved by a source side lately. */
    public double rate(BlockPos pos, Direction side, TransportType type, long now) {
        return rate(pos, side, 0, type, now);
    }

    public double rate(BlockPos pos, Direction side, int channel, TransportType type, long now) {
        TransferRecord record = lastTransfer(pos, side, channel, type);
        if (record == null || now - record.tick() > RATE_EXPIRY) {
            return 0;
        }
        long span = Math.max(1, now - record.windowStart());
        double current = record.windowMoved() * 20.0 / Math.max(span, RATE_WINDOW / 2);
        return Math.max(record.rate(), current);
    }

    /** Records that goods arrived at a target side. */
    public void noteReceived(BlockPos pos, Direction side, TransportType type, long now) {
        noteReceived(pos, side, 0, type, now);
    }

    public void noteReceived(BlockPos pos, Direction side, int channel, TransportType type, long now) {
        flow(type, pos, side, channel, true).received = now;
    }

    /** Tick of the last delivery to a target side, or -1. */
    public long lastReceived(BlockPos pos, Direction side, TransportType type) {
        Flow flow = flow(type, pos, side, 0, false);
        return flow == null ? -1 : flow.received;
    }

    /** Removes the run-time records of a block. */
    private void forget(BlockPos pos) {
        long key = pos.asLong();
        for (LayerState state : layerStates.values()) {
            state.flows.remove(key);
            state.sleep.remove(key);
        }
        sources.remove(key);
        idle.remove(key);
        refreshed.remove(key);
        portMasks.remove(key);
    }

    // Throughput limit

    /** Base limit of a layer: units per transfer and source side. */
    private static long baseLimit(String layer) {
        return TransportDefaults.baseThroughput(layer);
    }

    private ThroughputLimits limits(String layer) {
        return limits.computeIfAbsent(layer, id -> new ThroughputLimits(baseLimit(id)));
    }

    /** Throughput limit of a port side: the manual value of its block, otherwise the base limit times the upgrade factor. */
    public long throughput(TransportType type, BlockPos pos, Direction side) {
        if (source(pos).unlimited) {
            return WirelessBlock.UNLIMITED;
        }
        return throughput(type, pos, source(pos).upgrades[side.get3DDataValue()]);
    }

    /** Throughput limit of a channel: the limit of the side, but not more than the chosen quantity. */
    public long throughput(TransportType type, BlockPos pos, Direction side, int channel) {
        long limit = throughput(type, pos, side);
        long chosen = settings(pos, side, channel).quantity();
        return chosen > 0 ? Math.min(limit, chosen) : limit;
    }

    /** Throughput limit of a device without sides (wireless transporter) or of the block as such. */
    public long throughput(TransportType type, BlockPos pos) {
        return throughput(type, pos, source(pos).upgrades[UpgradeTable.BLOCK]);
    }

    private long throughput(TransportType type, BlockPos pos, Upgrades upgrades) {
        ThroughputLimits own = limits.get(type.id());
        if (own != null && own.overrideCount() > 0) {
            Long manual = own.overrideOf(coord(pos));
            if (manual != null) {
                return manual;
            }
        }
        long amount = UpgradeEffects.amount(type.id(), upgrades);
        // A universal pipe carries one type per channel but all types in one block: half the amount, at least 1
        return universalBlocks.contains(pos.asLong()) ? Math.max(1, amount / 2) : amount;
    }

    /** Sets a manual limit for a block. */
    public void setThroughput(TransportType type, BlockPos pos, long limit) {
        if (limits(type.id()).put(coord(pos), limit)) {
            setDirty();
        }
    }

    /** Removes the manual limit of a block. */
    public void clearThroughput(TransportType type, BlockPos pos) {
        ThroughputLimits own = limits.get(type.id());
        if (own != null && own.reset(coord(pos))) {
            setDirty();
        }
    }

    private static boolean isUnset(EndpointMode[] stored) {
        for (EndpointMode mode : stored) {
            if (mode != null) {
                return false;
            }
        }
        return true;
    }

    /** Network containing this block, or {@code null}. */
    public Network networkAt(TransportType type, BlockPos pos) {
        return registry.networkAt(type.id(), coord(pos));
    }

    // Change tracking

    /** A change inside one layer: clears its caches. */
    private void changedLayer(String layerId) {
        setDirty();
        stamp++;
        if (TransportType.DIGITAL.id().equals(layerId)) {
            clearCaches();
        } else {
            layer(layerId).clear();
        }
    }

    /** A change of the data of one block: clears the derived values and the caches of the layers it belongs to. */
    private void changedAt(BlockPos pos) {
        setDirty();
        stamp++;
        long key = pos.asLong();
        sources.remove(key);
        idle.remove(key);
        BlockCoord coord = coord(pos);
        for (NetworkGraph graph : registry.graphs()) {
            if (graph.contains(coord)) {
                layer(graph.layer()).clear();
            }
        }
    }

    /** A change that can reach several layers (coder networks). */
    private void changedAll() {
        setDirty();
        stamp++;
        sources.clear();
        clearCaches();
    }

    private void clearCaches() {
        for (LayerState state : layerStates.values()) {
            state.clear();
        }
    }

    // Targets

    /**
     * All targets (output sides) of the network, sorted by position, cached until the layer changes. Incomplete
     * lists (endpoints in unloaded chunks) expire after {@code INCOMPLETE_LIFETIME} ticks.
     */
    public List<Target> targets(ServerLevel level, TransportType type, Network network) {
        return cachedTargets(level, type, network).targets;
    }

    private CachedTargets cachedTargets(ServerLevel level, TransportType type, Network network) {
        LayerState state = layer(type.id());
        long now = level.getGameTime();
        CachedTargets cached = state.own.get(network.id());
        if (cached != null && cached.valid(now)) {
            return cached;
        }

        boolean[] complete = {true};
        List<Target> targets = buildTargets(level, type, network, complete);
        CachedTargets fresh = new CachedTargets(targets, complete[0] ? Long.MAX_VALUE : now + INCOMPLETE_LIFETIME,
                stamp, false);
        state.own.put(network.id(), fresh);
        return fresh;
    }

    /**
     * Targets of the network plus the networks coupled to it through coders (own network first).
     * <ul>
     * <li>1. no digital layer or non-quantity type: own targets</li>
     * <li>2. cache lookup by network id</li>
     * <li>3. own targets plus targets of every partner network</li>
     * <li>4. validity is the minimum over all parts</li>
     * </ul>
     */
    private CachedTargets coupledTargets(ServerLevel level, TransportType type, Network network) {
        if (type.behavior() != TransportType.Behavior.QUANTITY || !registry.hasLayer(TransportType.DIGITAL.id())) {
            return cachedTargets(level, type, network);
        }
        LayerState state = layer(type.id());
        long now = level.getGameTime();
        CachedTargets cached = state.coupled.get(network.id());
        if (cached != null && cached.valid(now)) {
            return cached;
        }

        CachedTargets own = cachedTargets(level, type, network);
        List<Network> partners = partnerNetworks(level, type, network);
        if (partners.isEmpty()) {
            state.coupled.put(network.id(), own);
            return own;
        }
        List<Target> all = new ArrayList<>(own.targets);
        long validUntil = own.validUntil;
        for (Network partner : partners) {
            CachedTargets part = cachedTargets(level, type, partner);
            all.addAll(part.targets);
            validUntil = Math.min(validUntil, part.validUntil);
        }
        CachedTargets combined = new CachedTargets(List.copyOf(all), validUntil, stamp, false);
        state.coupled.put(network.id(), combined);
        return combined;
    }

    /**
     * Targets of the network at {@code pos} including coder partners; used for wireless receivers.
     *
     * @param complete set to {@code false} when the list is incomplete
     */
    List<Target> attachedTargets(ServerLevel level, TransportType type, BlockPos pos, boolean[] complete) {
        Network network = networkAt(type, pos);
        if (network == null) {
            return List.of();
        }
        CachedTargets coupled = coupledTargets(level, type, network);
        if (coupled.validUntil != Long.MAX_VALUE) {
            complete[0] = false;
        }
        return coupled.targets;
    }

    /**
     * All targets a source in {@code network} can reach.
     * <ul>
     * <li>1. non-quantity types: {@link #targets}</li>
     * <li>2. cache lookup by network id</li>
     * <li>3. coupled targets (own network and coder partners)</li>
     * <li>4. per sending wireless transporter in these networks: receivers of its networks</li>
     * <li>5. duplicates removed; validity is the minimum over all parts</li>
     * </ul>
     */
    public List<Target> reachableTargets(ServerLevel level, TransportType type, Network network) {
        return reach(level, type, network).targets;
    }

    /** Like {@link #reachableTargets}, grouped by priority (highest first); cached with the list. */
    public List<List<Target>> reachableGroups(ServerLevel level, TransportType type, Network network) {
        return reach(level, type, network).groups();
    }

    private CachedTargets reach(ServerLevel level, TransportType type, Network network) {
        if (type.behavior() != TransportType.Behavior.QUANTITY) {
            return cachedTargets(level, type, network);
        }
        LayerState state = layer(type.id());
        long now = level.getGameTime();
        CachedTargets cached = state.full.get(network.id());
        if (cached != null && cached.valid(now)) {
            return cached;
        }

        CachedTargets coupled = coupledTargets(level, type, network);
        List<Network> networks = new ArrayList<>();
        networks.add(network);
        if (registry.hasLayer(TransportType.DIGITAL.id())) {
            networks.addAll(partnerNetworks(level, type, network));
        }
        java.util.Set<Target> all = new java.util.LinkedHashSet<>(coupled.targets);
        long validUntil = coupled.validUntil;
        boolean wirelessUsed = false;
        WirelessRegistry wireless = null;
        for (Network part : networks) {
            List<BlockPos> endpoints = new ArrayList<>();
            for (BlockCoord coord : part.endpointPositions()) {
                endpoints.add(toPos(coord));
            }
            endpoints.sort((a, b) -> Long.compare(a.asLong(), b.asLong()));
            for (BlockPos pos : endpoints) {
                if (!level.hasChunkAt(pos) || !(level.getBlockState(pos).getBlock() instanceof WirelessBlock transporter)) {
                    continue;
                }
                wirelessUsed = true;
                if (wireless == null) {
                    wireless = WirelessRegistry.get(level);
                }
                if (!transporter.cableChannel(this, level, pos, type, EndpointMode.SOURCE)) {
                    continue;
                }
                WirelessRegistry.Receivers receivers = wireless.receivers(level.getServer(), type,
                        wireless.networksOf(level, pos), level, blockUpgrades(pos));
                all.addAll(receivers.targets());
                if (!receivers.complete()) {
                    validUntil = Math.min(validUntil, now + INCOMPLETE_LIFETIME);
                }
            }
        }
        CachedTargets combined = new CachedTargets(List.copyOf(all), validUntil, stamp, wirelessUsed);
        state.full.put(network.id(), combined);
        return combined;
    }

    /**
     * Transport networks of the same type coupled to {@code network} through coders.
     * <ul>
     * <li>1. collect coder endpoints of the network in loaded chunks, sorted by position</li>
     * <li>2. per digital network (visited once): list all coders with their wireless networks and transport network id</li>
     * <li>3. resolve partner coders via {@link CoderLinks#partners} to their transport networks</li>
     * </ul>
     */
    private List<Network> partnerNetworks(ServerLevel level, TransportType type, Network network) {
        List<Network> result = new ArrayList<>();
        java.util.Set<Long> visited = new java.util.HashSet<>();
        List<BlockPos> endpoints = new ArrayList<>();
        for (BlockCoord coord : network.endpointPositions()) {
            endpoints.add(toPos(coord));
        }
        endpoints.sort((a, b) -> Long.compare(a.asLong(), b.asLong()));
        for (BlockPos pos : endpoints) {
            if (!level.hasChunkAt(pos) || !(level.getBlockState(pos).getBlock() instanceof CoderBlock)) {
                continue;
            }
            Network digital = registry.networkAt(TransportType.DIGITAL.id(), coord(pos));
            if (digital == null || !visited.add(digital.id())) {
                continue;
            }
            List<CoderLinks.Coder> coders = new ArrayList<>();
            WirelessRegistry wireless = WirelessRegistry.get(level);
            for (BlockCoord coord : digital.endpointPositions()) {
                BlockPos other = toPos(coord);
                Network transport = registry.networkAt(type.id(), coord);
                coders.add(new CoderLinks.Coder(other.asLong(), wireless.networksOf(level, other),
                        transport == null ? -1 : transport.id()));
            }
            for (CoderLinks.Coder partner : CoderLinks.partners(network.id(), coders)) {
                Network found = registry.networkAt(type.id(), coord(BlockPos.of(partner.pos())));
                if (found != null && !result.contains(found)) {
                    result.add(found);
                }
            }
        }
        return result;
    }

    /** Networks of {@code type} reachable from {@code network}: the network itself and its coder partners. */
    public List<Network> coupledNetworks(ServerLevel level, TransportType type, Network network) {
        List<Network> networks = new ArrayList<>();
        networks.add(network);
        if (type.behavior() == TransportType.Behavior.QUANTITY && registry.hasLayer(TransportType.DIGITAL.id())) {
            networks.addAll(partnerNetworks(level, type, network));
        }
        return networks;
    }

    /** Endpoints of the coupled networks that lie in unloaded chunks. */
    public int unloadedEndpoints(ServerLevel level, TransportType type, Network network) {
        int count = 0;
        for (Network part : coupledNetworks(level, type, network)) {
            for (BlockCoord coord : part.endpointPositions()) {
                if (!level.hasChunkAt(toPos(coord))) {
                    count++;
                }
            }
        }
        return count;
    }

    /** Source sides in the coupled networks (loaded chunks only). */
    public int sourceCount(ServerLevel level, TransportType type, Network network) {
        int count = 0;
        for (Network part : coupledNetworks(level, type, network)) {
            count += countPorts(level, type, part)[0];
        }
        return count;
    }

    /** Sorted distinct wireless networks of all coders in the digital network of this block. */
    public java.util.Set<Integer> digitalNetworks(ServerLevel level, BlockPos pos) {
        Network digital = registry.networkAt(TransportType.DIGITAL.id(), coord(pos));
        java.util.TreeSet<Integer> result = new java.util.TreeSet<>();
        if (digital != null) {
            WirelessRegistry wireless = WirelessRegistry.get(level);
            for (BlockCoord coord : digital.endpointPositions()) {
                result.addAll(wireless.networksOf(level, toPos(coord)));
            }
        }
        return result;
    }

    /**
     * Builds the target list of a network.
     * <ul>
     * <li>1. endpoints sorted by position</li>
     * <li>2. unloaded chunk: mark incomplete; non-conduit block: skip</li>
     * <li>3. per side with OUTPUT connection (and a matching port for multi-type conduits): add a target</li>
     * </ul>
     */
    private List<Target> buildTargets(ServerLevel level, TransportType type, Network network, boolean[] complete) {
        List<BlockPos> endpoints = new ArrayList<>(network.endpointCount());
        for (BlockCoord coord : network.endpointPositions()) {
            endpoints.add(new BlockPos(coord.x(), coord.y(), coord.z()));
        }
        endpoints.sort((a, b) -> Long.compare(a.asLong(), b.asLong()));

        List<Target> result = new ArrayList<>();
        for (BlockPos pos : endpoints) {
            if (!level.hasChunkAt(pos)) {
                complete[0] = false;
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof ConduitBlock conduit)) {
                continue;
            }
            for (Direction side : Sides.ALL) {
                Connection connection = conduit.connection(state, side);
                if (connection != Connection.SOURCE && connection != Connection.TARGET) {
                    continue;
                }
                int channels = UpgradeEffects.channels(upgrades(pos, side));
                for (int channel = 0; channel < channels; channel++) {
                    if (!type.equals(conduit.channelType(this, level, pos, side, channel))
                            || channelRole(conduit, level, pos, side, channel, type) != EndpointMode.TARGET) {
                        continue;
                    }
                    PortSettings effective = effectiveSettings(pos, side, channel, conduit.gating());
                    if (TransportType.ENERGY.equals(type)) {
                        // Energy knows no priority, redstone control or distribution mode (E183)
                        effective = effective.withPriority(0).withRedstone(RedstoneMode.IGNORE)
                                .withMode(DistributionMode.DEFAULT);
                    }
                    result.add(Target.of(type, level, pos, side, channel, accessFace(effective, side),
                            pos.relative(side), effective));
                }
            }
        }
        return List.copyOf(result);
    }

    /** Face of the storage a channel reaches: the chosen one, or the face towards the cable. */
    public static Direction accessFace(PortSettings settings, Direction side) {
        return settings.access() == PortSettings.AUTO_ACCESS ? side.getOpposite() : Direction.from3DDataValue(
                settings.access());
    }

    /**
     * Counts source and target sides of a network (loaded chunks only).
     *
     * @return {@code {sources, targets}}
     */
    public int[] countPorts(ServerLevel level, TransportType type, Network network) {
        int sources = 0;
        int targets = 0;
        for (BlockCoord coord : network.endpointPositions()) {
            BlockPos pos = new BlockPos(coord.x(), coord.y(), coord.z());
            if (!level.hasChunkAt(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof ConduitBlock conduit) {
                for (Direction side : Sides.ALL) {
                    Connection connection = conduit.connection(state, side);
                    if (connection != Connection.SOURCE && connection != Connection.TARGET) {
                        continue;
                    }
                    int channels = UpgradeEffects.channels(upgrades(pos, side));
                    for (int channel = 0; channel < channels; channel++) {
                        if (!type.equals(conduit.channelType(this, level, pos, side, channel))) {
                            continue;
                        }
                        EndpointMode role = channelRole(conduit, level, pos, side, channel, type);
                        if (role == EndpointMode.SOURCE) {
                            sources++;
                        } else if (role == EndpointMode.TARGET) {
                            targets++;
                        }
                    }
                }
            }
        }
        return new int[]{sources, targets};
    }

    // Persistence

    /**
     * Writes all state to NBT.
     * <ul>
     * <li>{@code layers}: per graph layer, node positions and data bytes (endpoint flag + side mask)</li>
     * <li>{@code ports}: per block, side role bytes (unset = -1)</li>
     * <li>{@code limits}: per layer, own throughput limits as position and value arrays</li>
     * <li>{@code settings}: per port key, side, priority, mode, blacklist flag, filter ids</li>
     * <li>{@code pointers}: per port key, side, round-robin value</li>
     * <li>{@code upgrades}: per block, upgrade counts</li>
         * <li>{@code severed}: per block, manually severed side mask</li>
     * </ul>
     * Signal outputs, back-off state and caches are not written.
     */
    @Override
    //? if >=1.21 {
    /*public CompoundTag save(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        return write(tag);
    }
    *///?} else {
    public CompoundTag save(CompoundTag tag) {
        return write(tag);
    }
    //?}

    /** Writes the state into {@code tag}; independent of the version-specific {@link SavedData#save}. */
    public CompoundTag write(CompoundTag tag) {
        ListTag layers = new ListTag();
        for (NetworkGraph graph : registry.graphs()) {
            List<NodeInfo> nodes = graph.snapshot();
            long[] positions = new long[nodes.size()];
            byte[] data = new byte[nodes.size()];
            for (int i = 0; i < nodes.size(); i++) {
                NodeInfo node = nodes.get(i);
                positions[i] = new BlockPos(node.pos().x(), node.pos().y(), node.pos().z()).asLong();
                data[i] = (byte) ((node.kind() == NodeKind.ENDPOINT ? ENDPOINT_FLAG : 0) | (node.sideMask() & MASK_BITS));
            }
            CompoundTag layer = new CompoundTag();
            layer.putString(TAG_ID, graph.layer());
            layer.putLongArray(TAG_POS, positions);
            layer.putByteArray(TAG_DATA, data);
            layers.add(layer);
        }
        tag.put(TAG_LAYERS, layers);
        tag.putInt(TAG_ROLE_DEFAULT, 1);


        ListTag saved = new ListTag();
        for (Map.Entry<String, ThroughputLimits> entry : limits.entrySet()) {
            Map<BlockCoord, Long> own = entry.getValue().overrides();
            if (own.isEmpty()) {
                continue;
            }
            long[] positions = new long[own.size()];
            long[] values = new long[own.size()];
            int i = 0;
            for (Map.Entry<BlockCoord, Long> limit : own.entrySet()) {
                BlockCoord c = limit.getKey();
                positions[i] = new BlockPos(c.x(), c.y(), c.z()).asLong();
                values[i] = limit.getValue();
                i++;
            }
            CompoundTag layer = new CompoundTag();
            layer.putString(TAG_ID, entry.getKey());
            layer.putLongArray(TAG_POS, positions);
            layer.putLongArray(TAG_VALUES, values);
            saved.add(layer);
        }
        tag.put(TAG_LIMITS, saved);
        tag.putInt(TAG_LIMITS_MANUAL, 1);

        ListTag savedSettings = new ListTag();
        for (Map.Entry<PortKey, PortSettings> entry : settings.entries().entrySet()) {
            PortSettings value = entry.getValue();
            CompoundTag item = new CompoundTag();
            item.putLong(TAG_POS, toPos(entry.getKey().pos()).asLong());
            item.putByte(TAG_SIDE, (byte) entry.getKey().side().ordinal());
            item.putByte(TAG_CHANNEL, (byte) entry.getKey().channel());
            if (value.enabled() != null) {
                item.putBoolean(TAG_ENABLED, value.enabled());
            }
            item.putString(TAG_ROLE, value.role().id());
            item.putByte(TAG_ACCESS, (byte) value.access());
            item.putLong(TAG_QUANTITY, value.quantity());
            item.putInt(TAG_DELAY, value.delay());
            if (!value.type().isEmpty()) {
                item.putString(TAG_TYPE, value.type());
            }
            item.putInt(TAG_PRIORITY, value.priority());
            item.putString(TAG_MODE, value.mode().id());
            item.putString(TAG_REDSTONE, value.redstone().id());
            item.putString(TAG_NAME, value.name());
            item.putBoolean(TAG_BLACKLIST, value.filter().blacklist());
            ListTag ids = new ListTag();
            for (String id : value.filter().ids()) {
                CompoundTag entry2 = new CompoundTag();
                entry2.putString(TAG_FILTER_ID, id);
                entry2.putBoolean(TAG_FILTER_BLACK, value.filter().isBlacklisted(id));
                ids.add(entry2);
            }
            item.put(TAG_IDS, ids);
            savedSettings.add(item);
        }
        tag.put(TAG_SETTINGS, savedSettings);

        ListTag savedPointers = new ListTag();
        for (Map.Entry<PortKey, Integer> entry : pointers.entries().entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putLong(TAG_POS, toPos(entry.getKey().pos()).asLong());
            item.putByte(TAG_SIDE, (byte) entry.getKey().side().ordinal());
            item.putByte(TAG_CHANNEL, (byte) entry.getKey().channel());
            item.putInt(TAG_VALUE, entry.getValue());
            savedPointers.add(item);
        }
        tag.put(TAG_POINTERS, savedPointers);

        ListTag savedUpgrades = new ListTag();
        for (Map.Entry<BlockCoord, Upgrades[]> entry : upgrades.entries().entrySet()) {
            for (int slot = 0; slot < UpgradeTable.SLOTS; slot++) {
                Upgrades set = entry.getValue()[slot];
                if (set.isEmpty()) {
                    continue;
                }
                CompoundTag item = new CompoundTag();
                item.putLong(TAG_POS, toPos(entry.getKey()).asLong());
                item.putInt(TAG_SLOT, slot);
                item.putIntArray(TAG_COUNTS, set.toArray());
                savedUpgrades.add(item);
            }
        }
        tag.put(TAG_UPGRADES, savedUpgrades);
        tag.putInt(TAG_UPGRADES_TIERED, 1);
        tag.putInt(TAG_ENERGY_ROLES, 1);

        ListTag savedSevered = new ListTag();
        for (Map.Entry<Long, Integer> entry : severed.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putLong(TAG_POS, entry.getKey());
            item.putInt(TAG_VALUE, entry.getValue());
            savedSevered.add(item);
        }
        tag.put(TAG_SEVERED, savedSevered);
        return tag;
    }

    /** Moves the roles of older saves into the settings of channel 0 of their sides. */
    private void adoptLegacyModes() {
        for (Map.Entry<Long, EndpointMode[]> entry : legacyModes.entrySet()) {
            BlockPos pos = BlockPos.of(entry.getKey());
            for (int side = 0; side < entry.getValue().length; side++) {
                EndpointMode mode = entry.getValue()[side];
                if (mode != null) {
                    setMode(pos, Sides.ALL[side], mode);
                }
            }
        }
        legacyModes.clear();
    }

    /**
     * Saves written before the source became the default role let every side without a chosen role act as a target.
     * To leave such worlds as they were, every side of every endpoint of a quantity layer that has no chosen role
     * gets the role target stored; sides of cables placed afterwards use the new default.
     */
    private void keepTargetDefault() {
        java.util.Set<String> quantityLayers = java.util.Set.of(TransportType.ITEM.id(), TransportType.FLUID.id(),
                TransportType.ENERGY.id(), TransportType.GAS.id());
        for (NetworkGraph graph : registry.graphs()) {
            if (!quantityLayers.contains(graph.layer())) {
                continue;
            }
            for (NodeInfo node : graph.snapshot()) {
                if (node.kind() != NodeKind.ENDPOINT) {
                    continue;
                }
                EndpointMode[] stored = legacyModes.computeIfAbsent(toPos(node.pos()).asLong(),
                        key -> new EndpointMode[Sides.ALL.length]);
                for (int side = 0; side < stored.length; side++) {
                    if (stored[side] == null) {
                        stored[side] = EndpointMode.TARGET;
                    }
                }
            }
        }
        setDirty();
    }

    /**
     * Saves written before limits were derived from the upgrades stored the derived value of every upgraded block as
     * its limit; those entries are dropped, leaving the manually set ones.
     */
    private void dropLegacyLimits() {
        for (ThroughputLimits limit : limits.values()) {
            for (BlockCoord coord : new ArrayList<>(limit.overrides().keySet())) {
                // The derived values belong to blocks that held throughput upgrades; those are leftover bases now (E181)
                for (int slot = 0; slot < UpgradeTable.SLOTS; slot++) {
                    if (upgrades.get(coord, slot).has(UpgradeType.BASE)) {
                        limit.reset(coord);
                        break;
                    }
                }
            }
        }
        setDirty();
    }

    /**
     * Upgrade counts of a save from before the performance tiers (E181): throughput, speed, types, dimension, smart,
     * channel. The three first kinds are gone; what the side held of them becomes a stack of upgrade bases, which the
     * player can take out of the performance slot and not put back in as an upgrade.
     */
    static int[] tieredCounts(int[] legacy) {
        int[] counts = new int[UpgradeType.VALUES.length];
        long bases = 0;
        for (int i = 0; i < 3 && i < legacy.length; i++) {
            bases += Math.max(0, legacy[i]);
        }
        counts[UpgradeType.BASE.ordinal()] = (int) Math.min(bases, UpgradeType.MAX_BASES);
        counts[UpgradeType.DIMENSION.ordinal()] = legacy.length > 3 ? legacy[3] : 0;
        counts[UpgradeType.SMART.ordinal()] = legacy.length > 4 ? legacy[4] : 0;
        counts[UpgradeType.CHANNEL.ordinal()] = legacy.length > 5 ? legacy[5] : 0;
        return counts;
    }

    /**
     * Energy sides that held the role "push" (which until E180 meant push and pull) lose it: they get their start role
     * again when the block next looks at its neighbour. For the other transport types push is the default role, so the
     * reset changes nothing for them.
     */
    private void resetEnergyPushRoles() {
        if (!registry.hasLayer(TransportType.ENERGY.id())) {
            return;
        }
        for (NodeInfo node : registry.graph(TransportType.ENERGY.id()).snapshot()) {
            BlockCoord coord = node.pos();
            for (int side = 0; side < SIDES; side++) {
                if (!settings.hasSide(coord, side)) {
                    continue;
                }
                for (int channel = 0; channel < CHANNELS; channel++) {
                    PortKey key = new PortKey(coord, io.github.fishgames.vectrum.core.network.Direction.VALUES[side],
                            channel);
                    PortSettings stored = settings.get(key);
                    if (stored.role() == ChannelRole.PUSH) {
                        settings.set(key, stored.withRole(ChannelRole.DEFAULT));
                    }
                }
            }
        }
        setDirty();
    }

    private static BlockPos toPos(BlockCoord c) {
        return new BlockPos(c.x(), c.y(), c.z());
    }

    private static PortKey readKey(LevelNetworks networks, CompoundTag item) {
        int side = item.getByte(TAG_SIDE);
        if (side < 0 || side >= io.github.fishgames.vectrum.core.network.Direction.VALUES.length) {
            return null;
        }
        int channel = item.getByte(TAG_CHANNEL);
        if (channel < 0 || channel >= PortKey.CHANNELS) {
            return null;
        }
        return new PortKey(networks.coord(BlockPos.of(item.getLong(TAG_POS))),
                io.github.fishgames.vectrum.core.network.Direction.VALUES[side], channel);
    }

    /**
     * Reads all state from NBT.
     * <ul>
     * <li>1. layers: rebuild each graph from positions and data bytes (endpoint flag, side mask)</li>
     * <li>2. ports: restore side roles; drop all-unset entries</li>
     * <li>3. limits: restore non-negative manual limits</li>
     * <li>4. settings: restore priority, mode (default when unknown) and filter; skip invalid sides</li>
     * <li>5. pointers, upgrades: restore</li>
     * </ul>
     */
    private static LevelNetworks load(String dimension, CompoundTag tag) {
        LevelNetworks networks = new LevelNetworks();
        networks.dimension = dimension;
        ListTag layers = tag.getList(TAG_LAYERS, Tag.TAG_COMPOUND);
        int total = 0;
        for (int i = 0; i < layers.size(); i++) {
            CompoundTag layer = layers.getCompound(i);
            NetworkGraph graph = networks.registry.graph(layer.getString(TAG_ID));
            long[] positions = layer.getLongArray(TAG_POS);
            byte[] data = layer.getByteArray(TAG_DATA);
            int count = Math.min(positions.length, data.length);
            for (int n = 0; n < count; n++) {
                BlockPos pos = BlockPos.of(positions[n]);
                NodeKind kind = (data[n] & ENDPOINT_FLAG) != 0 ? NodeKind.ENDPOINT : NodeKind.CABLE;
                BlockCoord coord = networks.coord(pos);
                if (!graph.contains(coord)) {
                    graph.add(coord, kind, data[n] & MASK_BITS);
                }
            }
            total += count;
        }
        ListTag ports = tag.getList(TAG_PORTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < ports.size(); i++) {
            CompoundTag port = ports.getCompound(i);
            byte[] stored = port.getByteArray(TAG_MODES);
            EndpointMode[] restored = new EndpointMode[Sides.ALL.length];
            for (int side = 0; side < restored.length; side++) {
                restored[side] = side < stored.length && stored[side] != UNSET_MODE
                        ? EndpointMode.byOrdinal(stored[side]) : null;
            }
            if (!isUnset(restored)) {
                networks.legacyModes.put(port.getLong(TAG_POS), restored);
            }
        }
        ListTag savedLimits = tag.getList(TAG_LIMITS, Tag.TAG_COMPOUND);
        for (int i = 0; i < savedLimits.size(); i++) {
            CompoundTag layer = savedLimits.getCompound(i);
            ThroughputLimits target = networks.limits(layer.getString(TAG_ID));
            long[] positions = layer.getLongArray(TAG_POS);
            long[] values = layer.getLongArray(TAG_VALUES);
            for (int n = 0; n < Math.min(positions.length, values.length); n++) {
                if (values[n] >= 0) {
                    target.put(networks.coord(BlockPos.of(positions[n])), values[n]);
                }
            }
        }
        ListTag savedSettings = tag.getList(TAG_SETTINGS, Tag.TAG_COMPOUND);
        for (int i = 0; i < savedSettings.size(); i++) {
            CompoundTag item = savedSettings.getCompound(i);
            PortKey key = readKey(networks, item);
            if (key == null) {
                continue;
            }
            DistributionMode mode = DistributionMode.byId(item.getString(TAG_MODE));
            java.util.Map<String, Boolean> ids = new java.util.LinkedHashMap<>();
            ListTag idList = item.getList(TAG_IDS, Tag.TAG_COMPOUND);
            for (int n = 0; n < idList.size(); n++) {
                CompoundTag listed = idList.getCompound(n);
                ids.put(listed.getString(TAG_FILTER_ID), listed.getBoolean(TAG_FILTER_BLACK));
            }
            RedstoneMode redstone = RedstoneMode.byId(item.getString(TAG_REDSTONE));
            networks.settings.set(key, new PortSettings(item.getInt(TAG_PRIORITY),
                    mode == null ? DistributionMode.DEFAULT : mode,
                    new ResourceFilter(item.getBoolean(TAG_BLACKLIST), ids),
                    redstone == null ? RedstoneMode.DEFAULT : redstone, item.getString(TAG_NAME),
                    item.contains(TAG_ENABLED) ? item.getBoolean(TAG_ENABLED) : null,
                    ChannelRole.byId(item.getString(TAG_ROLE)),
                    item.contains(TAG_ACCESS) ? item.getByte(TAG_ACCESS) : PortSettings.AUTO_ACCESS,
                    item.getLong(TAG_QUANTITY), item.getInt(TAG_DELAY), item.getString(TAG_TYPE)));
        }
        ListTag savedPointers = tag.getList(TAG_POINTERS, Tag.TAG_COMPOUND);
        for (int i = 0; i < savedPointers.size(); i++) {
            CompoundTag item = savedPointers.getCompound(i);
            PortKey key = readKey(networks, item);
            if (key != null) {
                networks.pointers.set(key, item.getInt(TAG_VALUE));
            }
        }
        ListTag savedUpgrades = tag.getList(TAG_UPGRADES, Tag.TAG_COMPOUND);
        boolean tiered = tag.contains(TAG_UPGRADES_TIERED);
        for (int i = 0; i < savedUpgrades.size(); i++) {
            CompoundTag item = savedUpgrades.getCompound(i);
            int slot = item.contains(TAG_SLOT) ? item.getInt(TAG_SLOT) : UpgradeTable.BLOCK;
            if (slot >= 0 && slot < UpgradeTable.SLOTS) {
                int[] counts = item.getIntArray(TAG_COUNTS);
                networks.upgrades.set(networks.coord(BlockPos.of(item.getLong(TAG_POS))), slot,
                        Upgrades.of(tiered ? counts : tieredCounts(counts)));
            }
        }
        ListTag savedSevered = tag.getList(TAG_SEVERED, Tag.TAG_COMPOUND);
        for (int i = 0; i < savedSevered.size(); i++) {
            CompoundTag item = savedSevered.getCompound(i);
            int mask = item.getInt(TAG_VALUE) & MASK_BITS;
            if (mask != 0) {
                networks.severed.put(item.getLong(TAG_POS), mask);
            }
        }
        if (!tag.contains(TAG_ROLE_DEFAULT)) {
            networks.keepTargetDefault();
        }
        if (!tag.contains(TAG_ENERGY_ROLES)) {
            networks.resetEnergyPushRoles();
        }
        networks.adoptLegacyModes();
        if (!tag.contains(TAG_LIMITS_MANUAL)) {
            networks.dropLegacyLimits();
        }
        Vectrum.LOGGER.debug("Loaded networks of {}: {} nodes, {} port mode entries",
                dimension, total, networks.settings.size());
        return networks;
    }

    /** Waiting state of a source block. */
    private static final class Idle {
        int ticks;
        long until;
        int step = 1;
    }
}
