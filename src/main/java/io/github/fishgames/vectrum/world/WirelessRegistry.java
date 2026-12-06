package io.github.fishgames.vectrum.world;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.block.CoderBlock;
import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.EndpointMode;
import io.github.fishgames.vectrum.block.WirelessBlock;
import io.github.fishgames.vectrum.core.network.BlockCoord;
import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.routing.Router;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.core.upgrade.Upgrades;
import io.github.fishgames.vectrum.core.wireless.WirelessTable;
import io.github.fishgames.vectrum.logistics.Target;
import io.github.fishgames.vectrum.transfer.Ports;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.TreeSet;

/**
 * Server-wide registry of wireless networks and the blocks (wireless transporters and coders) that belong to them,
 * across all dimensions, stored in
 * {@code data/vectrum_wireless.dat} of the overworld. Wraps {@link WirelessTable}, persists it and caches the receiver
 * lists per set of networks.
 */
public final class WirelessRegistry extends SavedData {
    private static final String DATA_NAME = "vectrum_wireless";
    private static final String TAG_BLOCKS = "blocks";
    private static final String TAG_NETWORKS = "networks";
    private static final String TAG_DEFINITIONS = "definitions";
    private static final String TAG_NEXT = "next";
    private static final String TAG_ID = "id";
    private static final String TAG_OWNER = "owner";
    private static final String TAG_OWNER_NAME = "owner_name";
    private static final String TAG_NAME = "name";
    private static final String TAG_PUBLIC = "public";
    private static final String TAG_KIND = "kind";
    private static final String TAG_DIM = "dim";
    private static final String TAG_POS = "pos";
    /** Lifetime in ticks of an incomplete target list (receivers in unloaded chunks). */
    private static final long INCOMPLETE_LIFETIME = 20;

    private final WirelessTable table = new WirelessTable();

    /** Cache key of a receiver list. */
    private record CacheKey(List<Integer> networks, String type, String dimension, boolean crossDimension) {
    }

    /**
     * Receiving sides reachable through a set of networks; {@code complete} is {@code false} when receivers sit in
     * unloaded chunks.
     *
     * @param groups   the targets grouped by priority, highest first
     * @param unloaded receiving blocks in unloaded chunks
     * @param locked   receiving blocks excluded by the dimension rule
     */
    public record Receivers(List<Target> targets, List<List<Target>> groups, boolean complete, int unloaded,
                            int locked) {
    }

    /** Cached receiver list with validity data. */
    private record Cached(long tableVersion, long stamp, long validUntil, Receivers receivers) {
    }

    private final Map<CacheKey, Cached> cache = new HashMap<>();

    private WirelessRegistry() {
    }

    public static WirelessRegistry get(MinecraftServer server) {
        //? if >=1.21 {
        /*return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(WirelessRegistry::new,
                WirelessRegistry::load, net.minecraft.util.datafix.DataFixTypes.LEVEL), DATA_NAME);
        *///?} else {
        return server.overworld().getDataStorage().computeIfAbsent(WirelessRegistry::load, WirelessRegistry::new,
                DATA_NAME);
        //?}
    }

    //? if >=1.21 {
    /*private static WirelessRegistry load(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        return load(tag);
    }
    *///?}

    public static WirelessRegistry get(ServerLevel level) {
        return get(level.getServer());
    }

    public static BlockCoord coord(Level level, BlockPos pos) {
        return new BlockCoord(level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
    }

    // Blocks

    public boolean contains(Level level, BlockPos pos) {
        return table.contains(coord(level, pos));
    }

    public void register(Level level, BlockPos pos) {
        if (table.register(coord(level, pos))) {
            changed();
        }
    }

    public void unregister(Level level, BlockPos pos) {
        // The block is already replaced when this runs, so it cannot be checked for a coder: a block that was in no
        // network cannot have coupled anything
        boolean inNetwork = !table.networksOf(coord(level, pos)).isEmpty();
        if (table.unregister(coord(level, pos))) {
            changed();
            if (inNetwork) {
                coderNetworksChanged(level.getServer());
            }
        }
    }

    /** Coupling of coders depends on the networks: every dimension drops what it cached about it. */
    private static void coderNetworksChanged(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            LevelNetworks.get(level).coderNetworksChanged();
        }
    }

    /** Networks of the transporter, ascending. */
    public Set<Integer> networksOf(Level level, BlockPos pos) {
        return table.networksOf(coord(level, pos));
    }

    /** What the block at the position joins: coders use coder networks, everything else transporter networks. */
    public static WirelessTable.Kind kindAt(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof CoderBlock
                ? WirelessTable.Kind.CODER : WirelessTable.Kind.TRANSPORTER;
    }

    /** Adds the block to a network of its kind or removes it; networks of the other kind are ignored. */
    public void select(Level level, BlockPos pos, int id, boolean on) {
        if (table.select(coord(level, pos), id, on, kindAt(level, pos))) {
            changed();
            if (level.getBlockState(pos).getBlock() instanceof CoderBlock) {
                coderNetworksChanged(level.getServer());
            }
        }
    }

    /** Transporters other than {@code except} that share a network and have a sending channel of the type. */
    public int senderCount(MinecraftServer server, TransportType type, Set<Integer> networks, BlockCoord except) {
        int count = 0;
        for (BlockCoord member : table.peers(networks)) {
            if (member.equals(except)) {
                continue;
            }
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION,
                    Vectrum.parse(member.dimension())));
            BlockPos pos = new BlockPos(member.x(), member.y(), member.z());
            if (level != null && level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof WirelessBlock block
                    && block.hasChannel(LevelNetworks.get(level), level, pos, type, EndpointMode.SOURCE)) {
                count++;
            }
        }
        return count;
    }

    /** The networks as text for chat and tooltips: {@code Name (#3), #4}, or {@code -} for none. */
    public String describe(Set<Integer> ids) {
        if (ids.isEmpty()) {
            return "-";
        }
        List<String> parts = new ArrayList<>();
        for (int id : new TreeSet<>(ids)) {
            WirelessTable.Network network = table.network(id);
            parts.add(network == null || network.name().isEmpty() ? "#" + id : network.name() + " (#" + id + ")");
        }
        return String.join(", ", parts);
    }

    /** Number of blocks (transporters and coders) in the network. */
    public int memberCount(int id) {
        return table.members(id).size();
    }

    // Networks

    /** Creates a network owned by the player. */
    public WirelessTable.Network create(UUID owner, String ownerName, String name, boolean isPublic,
                                        WirelessTable.Kind kind) {
        WirelessTable.Network network = table.create(owner, ownerName, name, isPublic, kind);
        changed();
        return network;
    }

    /** Whether the player may rename, hide or delete the network: its owner, or an operator. */
    public static boolean mayEdit(WirelessTable.Network network, UUID player, boolean operator) {
        return WirelessTable.mayEdit(network, player, operator);
    }

    /** Renames a network. @return whether the player may edit it and it exists */
    public boolean rename(int id, String name, UUID requester, boolean operator) {
        WirelessTable.Network network = table.network(id);
        if (!mayEdit(network, requester, operator) || !table.update(network.withName(name))) {
            return false;
        }
        changed();
        return true;
    }

    /** Changes the visibility of a network. @return whether the player may edit it and it exists */
    public boolean setPublic(int id, boolean isPublic, UUID requester, boolean operator) {
        WirelessTable.Network network = table.network(id);
        if (!mayEdit(network, requester, operator) || !table.update(network.withPublic(isPublic))) {
            return false;
        }
        changed();
        return true;
    }

    /** Deletes a network the player may edit. @return whether it was deleted */
    public boolean delete(int id, UUID requester, boolean operator, MinecraftServer server) {
        WirelessTable.Network network = table.network(id);
        if (!mayEdit(network, requester, operator) || !table.delete(id)) {
            return false;
        }
        changed();
        coderNetworksChanged(server);
        return true;
    }

    /** The list a block shows to a player (see {@link WirelessTable#list}). */
    public List<WirelessTable.Network> list(UUID player, Set<Integer> selected, String search,
                                            WirelessTable.Kind kind) {
        return table.list(player, selected, search, kind);
    }

    public WirelessTable.Network network(int id) {
        return table.network(id);
    }

    /** All networks, ascending by id. */
    public java.util.Collection<WirelessTable.Network> networks() {
        return table.networks();
    }

    /** Id the next network gets. */
    public int nextId() {
        return table.nextId();
    }

    private void changed() {
        setDirty();
        LevelNetworks.touchWireless();
    }

    // Targets

    /**
     * All receiving sides of the transporters that share one of the networks, for this type, in any dimension.
     * <ul>
     * <li>1. cache hit when table version, stamp and validity match</li>
     * <li>2. per transporter: skip unknown dimension; incomplete on unloaded chunk; queue stale entry when the block
     * is no longer a wireless transporter; skip when the link is not allowed by the upgrades</li>
     * <li>3. per side and enabled receiving channel of the type: a storage gives a target with the settings of the
     * channel, a cable gives the targets of its network (coder partners included)</li>
     * <li>4. unregister stale entries; remove duplicates</li>
     * <li>5. cache the result (unbounded validity when complete, {@code INCOMPLETE_LIFETIME} ticks otherwise)</li>
     * </ul>
     */
    public Receivers receivers(MinecraftServer server, TransportType type, Set<Integer> senderNetworks,
                               Level senderLevel, Upgrades senderUpgrades) {
        long now = server.getTickCount();
        long stamp = LevelNetworks.stamp();
        String senderDimension = senderLevel.dimension().location().toString();
        CacheKey key = new CacheKey(List.copyOf(new TreeSet<>(senderNetworks)), type.id(), senderDimension,
                UpgradeEffects.dimensionUnlocked(senderUpgrades));
        Cached cached = cache.get(key);
        if (cached != null && cached.tableVersion() == table.version() && cached.stamp() == stamp
                && now < cached.validUntil()) {
            return cached.receivers();
        }

        boolean complete = true;
        int unloaded = 0;
        int locked = 0;
        List<Target> result = new ArrayList<>();
        List<BlockCoord> stale = new ArrayList<>();
        for (BlockCoord member : table.peers(senderNetworks)) {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Vectrum.parse(member.dimension())));
            if (level == null) {
                continue;
            }
            BlockPos pos = new BlockPos(member.x(), member.y(), member.z());
            if (!level.hasChunkAt(pos)) {
                complete = false;
                unloaded++;
                continue;
            }
            if (level.getBlockState(pos).getBlock() instanceof CoderBlock) {
                continue;
            }
            if (!(level.getBlockState(pos).getBlock() instanceof WirelessBlock wireless)) {
                stale.add(member);
                continue;
            }
            LevelNetworks networks = LevelNetworks.get(level);
            if (!UpgradeEffects.canLink(level.dimension().equals(senderLevel.dimension()), senderUpgrades,
                    networks.blockUpgrades(pos))) {
                locked++;
                continue;
            }
            if (!receivingTargets(level, networks, wireless, type, pos, result)) {
                complete = false;
            }
        }
        for (BlockCoord member : stale) {
            table.unregister(member);
        }
        if (!stale.isEmpty()) {
            changed();
        }
        List<Target> distinct = List.copyOf(new LinkedHashSet<>(result));
        Receivers found = new Receivers(distinct,
                Router.groupByPriority(distinct, target -> target.settings().priority()), complete, unloaded, locked);
        cache.put(key, new Cached(table.version(), LevelNetworks.stamp(),
                complete ? Long.MAX_VALUE : now + INCOMPLETE_LIFETIME, found));
        return found;
    }

    /**
     * Adds the receiving targets of one transporter.
     *
     * @return {@code false} when the list is incomplete
     */
    private static boolean receivingTargets(ServerLevel level, LevelNetworks networks, WirelessBlock wireless,
                                            TransportType type, BlockPos pos, List<Target> result) {
        boolean complete = true;
        boolean cable = false;
        for (Direction side : Sides.ALL) {
            BlockPos neighbour = pos.relative(side);
            if (!level.hasChunkAt(neighbour)) {
                continue;
            }
            boolean cableSide = level.getBlockState(neighbour).getBlock() instanceof ConduitBlock conduit
                    && conduit.carries(type);
            int channels = io.github.fishgames.vectrum.core.upgrade.UpgradeEffects.channels(networks.upgrades(pos, side));
            for (int channel = 0; channel < channels; channel++) {
                if (!type.equals(wireless.channelType(networks, level, pos, side, channel))
                        || networks.channelRole(pos, side, channel, WirelessBlock.DEFAULT_ROLE) != EndpointMode.TARGET) {
                    continue;
                }
                if (cableSide) {
                    cable = true;
                    continue;
                }
                PortSettings effective = networks.effectiveSettings(pos, side, channel, LevelNetworks.Gating.CHANNEL);
                if (Ports.find(type, level, neighbour, LevelNetworks.accessFace(effective, side)) != null) {
                    result.add(Target.of(type, level, pos, side, channel,
                            LevelNetworks.accessFace(effective, side), neighbour, effective));
                }
            }
        }
        if (cable) {
            boolean[] attachedComplete = {true};
            result.addAll(networks.attachedTargets(level, type, pos, attachedComplete));
            complete = attachedComplete[0];
        }
        return complete;
    }

    // Persistence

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
        ListTag definitions = new ListTag();
        for (WirelessTable.Network network : table.networks()) {
            CompoundTag item = new CompoundTag();
            item.putInt(TAG_ID, network.id());
            item.putUUID(TAG_OWNER, network.owner());
            item.putString(TAG_OWNER_NAME, network.ownerName());
            item.putString(TAG_NAME, network.name());
            item.putBoolean(TAG_PUBLIC, network.isPublic());
            item.putInt(TAG_KIND, network.kind().ordinal());
            definitions.add(item);
        }
        tag.put(TAG_DEFINITIONS, definitions);
        tag.putInt(TAG_NEXT, table.nextId());
        ListTag blocks = new ListTag();
        for (Map.Entry<BlockCoord, Set<Integer>> entry : table.entries().entrySet()) {
            BlockCoord c = entry.getKey();
            CompoundTag item = new CompoundTag();
            item.putString(TAG_DIM, c.dimension());
            item.putLong(TAG_POS, new BlockPos(c.x(), c.y(), c.z()).asLong());
            item.putIntArray(TAG_NETWORKS, entry.getValue().stream().mapToInt(Integer::intValue).toArray());
            blocks.add(item);
        }
        tag.put(TAG_BLOCKS, blocks);
        return tag;
    }

    private static WirelessRegistry load(CompoundTag tag) {
        WirelessRegistry registry = new WirelessRegistry();
        ListTag definitions = tag.getList(TAG_DEFINITIONS, Tag.TAG_COMPOUND);
        for (int i = 0; i < definitions.size(); i++) {
            CompoundTag item = definitions.getCompound(i);
            registry.table.restoreNetwork(new WirelessTable.Network(item.getInt(TAG_ID), item.getUUID(TAG_OWNER),
                    item.getString(TAG_OWNER_NAME), WirelessTable.clean(item.getString(TAG_NAME)),
                    item.getBoolean(TAG_PUBLIC), WirelessTable.Kind.byOrdinal(item.getInt(TAG_KIND))));
        }
        registry.table.restoreNextId(tag.getInt(TAG_NEXT));
        ListTag blocks = tag.getList(TAG_BLOCKS, Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag item = blocks.getCompound(i);
            BlockPos pos = BlockPos.of(item.getLong(TAG_POS));
            List<Integer> selected = new ArrayList<>();
            for (int id : item.getIntArray(TAG_NETWORKS)) {
                selected.add(id);
            }
            registry.table.restore(new BlockCoord(item.getString(TAG_DIM), pos.getX(), pos.getY(), pos.getZ()),
                    selected);
        }
        return registry;
    }
}
