package io.github.fishgames.vectrum.block;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.routing.ChannelRole;
import io.github.fishgames.vectrum.core.routing.EnergyTraits;
import io.github.fishgames.vectrum.core.network.NodeKind;
import io.github.fishgames.vectrum.gui.EndpointMenu;
import io.github.fishgames.vectrum.gui.PipeMenu;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.routing.PortSettings;
import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.registry.ModItems;
import io.github.fishgames.vectrum.block.entity.RelayEntity;
import io.github.fishgames.vectrum.logistics.Signals;
import io.github.fishgames.vectrum.logistics.Transport;
import io.github.fishgames.vectrum.logistics.WorkBudget;
import io.github.fishgames.vectrum.transfer.Port;
import io.github.fishgames.vectrum.transfer.Ports;
import io.github.fishgames.vectrum.transfer.RedstonePorts;
import io.github.fishgames.vectrum.world.LevelNetworks;
import io.github.fishgames.vectrum.world.WirelessRegistry;
import io.github.fishgames.vectrum.world.Sides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.ticks.TickPriority;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Base class of cable and endpoint blocks (network nodes without block entity).
 * <ul>
 *   <li>Block state: one {@link Connection} per side (none, link, input, output).</li>
 *   <li>Chosen role per side: stored in {@link LevelNetworks}.</li>
 *   <li>Node with at least one attached inventory: {@link NodeKind#ENDPOINT}.</li>
 *   <li>Sources tick through scheduled block ticks.</li>
 * </ul>
 */
public abstract class ConduitBlock extends Block implements NetworkBlock, ChannelBlock {
    public static final EnumProperty<Connection> DOWN = EnumProperty.create("down", Connection.class);
    public static final EnumProperty<Connection> UP = EnumProperty.create("up", Connection.class);
    public static final EnumProperty<Connection> NORTH = EnumProperty.create("north", Connection.class);
    public static final EnumProperty<Connection> SOUTH = EnumProperty.create("south", Connection.class);
    public static final EnumProperty<Connection> WEST = EnumProperty.create("west", Connection.class);
    public static final EnumProperty<Connection> EAST = EnumProperty.create("east", Connection.class);
    /** Side properties in {@link Sides#ALL} order: down, up, north, south, west, east. */
    public static final List<EnumProperty<Connection>> SIDES = List.of(DOWN, UP, NORTH, SOUTH, WEST, EAST);

    /** Shape measures in pixels (16 = one block), see {@link CableShapes#build}; port plates are never part of a shape. */
    public record ShapeSpec(double coreLo, double coreHi, double armLo, double armHi) {
        VoxelShape build(int armMask) {
            return CableShapes.build(armMask, coreLo, coreHi, armLo, armHi);
        }
    }

    private final List<TransportType> types;
    /** Whether this block carries a redstone signal (no quantities). */
    private final boolean signal;
    private final ShapeSpec selectionSpec;
    private final ShapeSpec collisionSpec;
    /** Placement/interaction shape while a matching item is held, or {@code null} for a fixed shape. */
    private final ShapeSpec expandedSelectionSpec;
    private final ConcurrentMap<Integer, VoxelShape> selectionShapes = new ConcurrentHashMap<>();
    private final ConcurrentMap<Integer, VoxelShape> expandedSelectionShapes = new ConcurrentHashMap<>();
    private final ConcurrentMap<Integer, VoxelShape> collisionShapes = new ConcurrentHashMap<>();

    protected ConduitBlock(List<TransportType> types, Properties properties, ShapeSpec selection, ShapeSpec collision) {
        this(types, properties, selection, collision, null);
    }

    /**
     * @param expandedSelection placement/interaction shape used while the player holds the wrench, a cable, a coder
     *                          or a wireless transporter ({@link #isExpandTrigger}); {@code null} keeps {@code selection}
     *                          fixed regardless of the held item.
     */
    protected ConduitBlock(List<TransportType> types, Properties properties, ShapeSpec selection, ShapeSpec collision,
                           ShapeSpec expandedSelection) {
        super(properties);
        this.types = List.copyOf(types);
        this.signal = types.size() == 1 && types.get(0).behavior() == TransportType.Behavior.SIGNAL;
        this.selectionSpec = selection;
        this.collisionSpec = collision;
        this.expandedSelectionSpec = expandedSelection;
        BlockState state = stateDefinition.any();
        for (EnumProperty<Connection> property : SIDES) {
            state = state.setValue(property, Connection.NONE);
        }
        registerDefaultState(state);
    }

    @Override
    public List<TransportType> transportTypes() {
        return types;
    }

    /** Redstone signal block. */
    public boolean isSignalBlock() {
        return signal;
    }

    /**
     * Whether the upgrade can be installed in this block: the performance and channel upgrades in every quantity
     * cable, the smart upgrade in every one but the energy cable (E183).
     */
    public boolean takesUpgrade(UpgradeType type) {
        if (!acceptsUpgrades() || !type.fits(upgradeKind())) {
            return false;
        }
        return type != UpgradeType.SMART || !directionless();
    }

    /** Whether the block accepts upgrades (quantity ports only). */
    public boolean acceptsUpgrades() {
        return !signal && !portless();
    }

    /**
     * Whether the block works with channels: quantity cables, single-type or universal. Their settings are per
     * channel, with the smart upgrade unlocking filter, access side, redstone and distribution mode. On a block
     * with several types each channel has its own type, see {@link #channelType}.
     */
    public boolean channels() {
        return acceptsUpgrades();
    }

    /** Whether the block is a universal pipe: several types in one block, which halves its throughput. */
    public boolean universal() {
        return hasTypeChoice() && !(this instanceof CoderBlock);
    }

    /** Whether a channel of the block can be set to one of several transport types. */
    public boolean hasTypeChoice() {
        return channels() && types.size() > 1;
    }

    /**
     * Transport type of a channel: on a single-type block that type, otherwise the chosen type, or when none is
     * chosen the first type the storage next to the side offers (the first type of the block when it offers none).
     */
    public TransportType channelType(LevelNetworks networks, Level level, BlockPos pos, Direction side, int channel) {
        if (types.size() == 1) {
            return types.get(0);
        }
        String chosen = networks.settings(pos, side, channel).type();
        for (TransportType type : types) {
            if (type.id().equals(chosen)) {
                return type;
            }
        }
        BlockPos neighbour = pos.relative(side);
        if (level.hasChunkAt(neighbour)) {
            Direction face = LevelNetworks.accessFace(networks.effectiveSettings(pos, side, channel, gating()), side);
            for (TransportType type : types) {
                if (Ports.find(type, level, neighbour, face) != null) {
                    return type;
                }
            }
        }
        return types.get(0);
    }

    /** The unlock rules of the block's settings. */
    public LevelNetworks.Gating gating() {
        return channels() ? LevelNetworks.Gating.CHANNEL : LevelNetworks.Gating.FREE;
    }

    /** Which upgrades the block takes. */
    public UpgradeType.Kind upgradeKind() {
        return channels() ? UpgradeType.Kind.CHANNEL_CABLE : UpgradeType.Kind.LEGACY_CABLE;
    }

    /** {@code true}: the block never has inventory port sides (network cable, coder). */
    protected boolean portless() {
        return false;
    }

    /** {@code true}: the block is always an active endpoint. */
    protected abstract boolean alwaysActive();

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DOWN, UP, NORTH, SOUTH, WEST, EAST);
    }

    // State reading

    public Connection connection(BlockState state, Direction side) {
        return state.getValue(SIDES.get(side.get3DDataValue()));
    }

    /** Bit mask of the {@link Connection#LINK} sides. */
    public int linkMask(BlockState state) {
        return maskOf(state, Connection.LINK);
    }

    private int portMask(BlockState state) {
        return maskOf(state, Connection.SOURCE) | maskOf(state, Connection.TARGET);
    }

    /** Bit mask of all sides with an arm: links, inputs and outputs. */
    private int armMask(BlockState state) {
        return linkMask(state) | portMask(state);
    }

    private int maskOf(BlockState state, Connection wanted) {
        int mask = 0;
        for (int i = 0; i < SIDES.size(); i++) {
            if (state.getValue(SIDES.get(i)) == wanted) {
                mask |= 1 << i;
            }
        }
        return mask;
    }

    /** Whether a side has an attached inventory (input or output). */
    public boolean hasPort(BlockState state) {
        return portMask(state) != 0;
    }

    public boolean hasSource(BlockState state) {
        return maskOf(state, Connection.SOURCE) != 0;
    }

    /** Whether the block moves goods from some of its sides: it has a source (pull) side. */
    public boolean hasTransportSide(BlockState state) {
        return hasSource(state);
    }

    /** Whether the block is the energy cable, which carries nothing but energy. */
    public boolean directionless() {
        return types.size() == 1 && TransportType.ENERGY.equals(types.get(0));
    }

    /** Whether the block ticks: quantity types with a transport side, redstone with any port. */
    private boolean needsTick(BlockState state) {
        if (portless()) {
            return false;
        }
        return signal ? hasPort(state) : hasTransportSide(state);
    }

    /** Ticks until the next tick: redstone has its own interval, otherwise the shortest interval of a port side. */
    private int tickInterval(Level level, LevelNetworks networks, BlockPos pos, BlockState state) {
        if (signal) {
            return VectrumConfig.get().redstoneInterval();
        }
        int shortest = Integer.MAX_VALUE;
        for (Direction side : Sides.ALL) {
            Connection connection = connection(state, side);
            if (connection != Connection.SOURCE && connection != Connection.TARGET) {
                continue;
            }
            int channels = UpgradeEffects.channels(networks.upgrades(pos, side));
            for (int channel = 0; channel < channels; channel++) {
                if (networks.settings(pos, side, channel).enabled(channel)) {
                    shortest = Math.min(shortest, networks.interval(channelType(networks, level, pos, side, channel),
                            pos, side, channel));
                }
            }
        }
        return shortest == Integer.MAX_VALUE ? VectrumConfig.get().transferInterval(0) : shortest;
    }

    /** Ticks until the first tick of a block that starts ticking: the interval plus the offset of its position. */
    private int startDelay(Level level, LevelNetworks networks, BlockPos pos, BlockState state) {
        int interval = tickInterval(level, networks, pos, state);
        return interval + WorkBudget.phase(pos, interval);
    }

    /**
     * Node kind in the network of {@code type}.
     * <ul>
     *   <li>{@code alwaysActive()}: endpoint.</li>
     *   <li>Otherwise: endpoint with any input/output side, otherwise cable; the channels of a multi-type block
     *       each carry one type.</li>
     * </ul>
     */
    public NodeKind nodeKind(Level level, BlockPos pos, BlockState state, TransportType type) {
        if (alwaysActive()) {
            return NodeKind.ENDPOINT;
        }
        // The channels decide which type a side carries, so any port side makes the block an endpoint
        return portMask(state) != 0 ? NodeKind.ENDPOINT : NodeKind.CABLE;
    }

    /**
     * Registers the block as a node in the network of each of its types.
     *
     * @param always {@code false}: register only when kind or link sides differ from the network
     */
    private void syncGraph(ServerLevel level, BlockPos pos, BlockState state, boolean always) {
        LevelNetworks networks = LevelNetworks.get(level);
        int links = linkMask(state);
        for (TransportType type : types) {
            NodeKind kind = nodeKind(level, pos, state, type);
            if (always || !networks.matches(type, pos, kind, links)) {
                networks.put(type, pos, kind, links);
            }
        }
    }

    /** First port at the neighbour position offering one of this block's types, or {@code null}. */
    private Port findPort(Level level, BlockPos neighbour, Direction neighbourSide) {
        for (TransportType type : types) {
            Port port = Ports.find(type, level, neighbour, neighbourSide);
            if (port != null) {
                return port;
            }
        }
        return null;
    }

    /**
     * Whether the neighbour offers a port to the side: at the face towards the cable, or at the face a channel of the
     * side is set to access.
     */
    private boolean portNear(LevelNetworks networks, Level level, BlockPos pos, Direction side, BlockPos neighbour) {
        if (findPort(level, neighbour, side.getOpposite()) != null) {
            return true;
        }
        if (networks == null || !channels()) {
            return false;
        }
        int channels = UpgradeEffects.channels(networks.upgrades(pos, side));
        for (int channel = 0; channel < channels; channel++) {
            PortSettings settings = networks.effectiveSettings(pos, side, channel, LevelNetworks.Gating.CHANNEL);
            if (settings.access() != PortSettings.AUTO_ACCESS
                    && findPort(level, neighbour, LevelNetworks.accessFace(settings, side)) != null) {
                return true;
            }
        }
        return false;
    }

    // Roles

    /**
     * Default role of a side without a chosen role.
     * <ul>
     *   <li>Quantity types: {@link EndpointMode#DEFAULT}.</li>
     *   <li>Redstone: input next to a signal source, output next to a block that processes signals, otherwise
     *       off.</li>
     * </ul>
     */
    public EndpointMode defaultMode(Level level, BlockPos neighbour) {
        return defaultMode(level, neighbour, types.get(0));
    }

    /**
     * Default role of a channel of the side {@code side} that carries {@code type}: for energy the start role the
     * neighbour's storage suggests (E180), otherwise as {@link #defaultMode(Level, BlockPos, TransportType)}.
     */
    @Override
    public EndpointMode defaultMode(Level level, BlockPos pos, Direction side, TransportType type) {
        if (!signal && TransportType.ENERGY.equals(type)) {
            EnergyTraits traits = energyTraits(level, pos, side);
            return traits == null ? EndpointMode.DEFAULT : modeOf(traits.startRole());
        }
        return defaultMode(level, pos.relative(side), type);
    }

    private static EndpointMode modeOf(ChannelRole role) {
        return role == ChannelRole.PULL ? EndpointMode.SOURCE : EndpointMode.TARGET;
    }

    /** What the energy storage next to the side reports about itself, or {@code null} when there is none. */
    protected EnergyTraits energyTraits(Level level, BlockPos pos, Direction side) {
        BlockPos neighbour = pos.relative(side);
        if (!level.hasChunkAt(neighbour)) {
            return null;
        }
        Port port = Ports.find(TransportType.ENERGY, level, neighbour, side.getOpposite());
        return port == null ? null : port.energyTraits();
    }

    /** Default role of a channel that carries {@code type}: push. */
    public EndpointMode defaultMode(Level level, BlockPos neighbour, TransportType type) {
        if (signal) {
            BlockState state = level.getBlockState(neighbour);
            if (state.isSignalSource()) {
                return EndpointMode.SOURCE;
            }
            return RedstonePorts.processesSignal(state) ? EndpointMode.TARGET : EndpointMode.OFF;
        }
        return EndpointMode.DEFAULT;
    }

    /** Chosen role of the side, or the default role. */
    public EndpointMode effectiveMode(LevelNetworks networks, Level level, BlockPos pos, Direction side) {
        BlockPos neighbour = pos.relative(side);
        if (!signal && types.contains(TransportType.ENERGY)) {
            fixStartRoles(networks, level, pos, side);
        }
        if (!hasTypeChoice()) {
            return networks.sideMode(pos, side, defaultMode(level, neighbour));
        }
        return networks.sideModeBy(pos, side,
                channel -> defaultMode(level, neighbour, channelType(networks, level, pos, side, channel)));
    }

    /**
     * Fixes the role of the energy channels of a side that have none yet: the first time the cable meets the storage it
     * takes the start role the storage suggests (E180) and keeps it, whatever the neighbour reports later.
     */
    private void fixStartRoles(LevelNetworks networks, Level level, BlockPos pos, Direction side) {
        int channels = UpgradeEffects.channels(networks.upgrades(pos, side));
        for (int channel = 0; channel < channels; channel++) {
            PortSettings stored = networks.settings(pos, side, channel);
            if (stored.role() != ChannelRole.DEFAULT || !stored.enabled(channel)
                    || !TransportType.ENERGY.equals(channelType(networks, level, pos, side, channel))) {
                continue;
            }
            EnergyTraits traits = energyTraits(level, pos, side);
            if (traits != null) {
                networks.setSettings(pos, side, channel, stored.withRole(traits.startRole()));
            }
        }
    }

    // State computation

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return computeState(context.getLevel(), context.getClickedPos(), defaultBlockState());
    }

    /**
     * Computes the {@link Connection} of every side.
     * <ul>
     *   <li>Neighbour in an unloaded chunk: side keeps its value.</li>
     *   <li>Neighbour is a network block sharing a type and the side was not manually severed: LINK.</li>
     *   <li>Server only, not portless: role effective for the side; not OFF and port found: INPUT (role IN) or OUTPUT.</li>
     *   <li>Otherwise: NONE.</li>
     * </ul>
     */
    private BlockState computeState(Level level, BlockPos pos, BlockState state) {
        LevelNetworks networks = level instanceof ServerLevel server ? LevelNetworks.get(server) : null;
        for (int i = 0; i < SIDES.size(); i++) {
            Direction side = Sides.ALL[i];
            BlockPos neighbourPos = pos.relative(side);
            if (!level.hasChunkAt(neighbourPos)) {
                continue;
            }
            Connection connection = Connection.NONE;
            if (NetworkBlock.connectsAny(level.getBlockState(neighbourPos), types)
                    && (networks == null || !networks.isSevered(pos, side))) {
                connection = Connection.LINK;
            } else if (networks != null && !portless()) {
                EndpointMode mode = effectiveMode(networks, level, pos, side);
                if (mode != EndpointMode.OFF && portNear(networks, level, pos, side, neighbourPos)) {
                    connection = mode == EndpointMode.SOURCE ? Connection.SOURCE : Connection.TARGET;
                }
            } else if (networks == null && !signal && !portless()
                    && findPort(level, neighbourPos, side.getOpposite()) != null) {
                // Client prediction of a new block: no settings are stored yet, so the side has the default role
                // (push). The server sends the same state, so the block is not rebuilt a second time.
                connection = Connection.TARGET;
            }
            state = state.setValue(SIDES.get(i), connection);
        }
        return state;
    }

    /**
     * Client prediction of the link towards a neighbour. A block the player places sets the shape of the neighbouring
     * cables on the client at once, so the arm towards it shows without waiting for the server (a state sent by the
     * server does not trigger this method). The server computes the real state in {@link #refresh}; both agree except
     * for a manually severed link, which the server corrects.
     */
    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                  net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (level.isClientSide()) {
            EnumProperty<Connection> property = SIDES.get(direction.get3DDataValue());
            Connection current = state.getValue(property);
            boolean linked = NetworkBlock.connectsAny(neighbourState, types);
            if (linked && current != Connection.LINK) {
                return state.setValue(property, Connection.LINK);
            }
            if (!linked && current == Connection.LINK) {
                return state.setValue(property, Connection.NONE);
            }
        }
        return state;
    }

    /**
     * Recomputes the state.
     * <ul>
     *   <li>State changed: sets the new state.</li>
     *   <li>Otherwise, signal block: updates the network signal.</li>
     *   <li>Otherwise, ticking block: schedules a tick.</li>
     * </ul>
     */
    public void refresh(Level level, BlockPos pos) {
        refresh(level, pos, true);
    }

    /**
     * Like {@link #refresh(Level, BlockPos)}; {@code external}: caused by a change outside the tick, which ends the
     * waiting phase of an idle source and counts as the periodic check.
     */
    private void refresh(Level level, BlockPos pos, boolean external) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() != this) {
            return;
        }
        LevelNetworks networks = level instanceof ServerLevel server ? LevelNetworks.get(server) : null;
        if (networks != null && directionless()) {
            dropSmartUpgrades(level, pos, networks);
        }
        BlockState updated = computeState(level, pos, state);
        if (networks != null && external) {
            networks.wakeIdle(pos);
            networks.noteRefreshed(pos, level.getGameTime());
        }
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
        } else if (networks != null) {
            ServerLevel server = (ServerLevel) level;
            if (signal) {
                // Network signal
                Signals.update(server, networks, pos);
            }
            if (external && !signal && types.size() > 1) {
                networks.notePorts(pos, portSignature(level, pos, state));
            }
            syncRelay(server, pos, state);
            if (external && needsTick(state)) {
                // Tick
                server.scheduleTick(pos, this, startDelay(level, networks, pos, state));
            }
        }
    }

    /**
     * The energy cable takes no smart upgrade (E183): one that a world still holds from before is dropped as an item
     * the next time the block looks around.
     */
    private void dropSmartUpgrades(Level level, BlockPos pos, LevelNetworks networks) {
        for (Direction side : Sides.ALL) {
            io.github.fishgames.vectrum.core.upgrade.Upgrades installed = networks.upgrades(pos, side);
            if (installed.has(UpgradeType.SMART)) {
                networks.setUpgrades(pos, side, installed.with(UpgradeType.SMART, 0));
                Block.popResource(level, pos, ModItems.stack(UpgradeType.SMART, 1));
            }
        }
    }

    /**
     * Whether the side takes no part in pulling because the neighbour pushes into the cable itself (a relay storage,
     * see {@link RelayEntity}). Cables without relay support never are.
     */
    public boolean passive(Level level, BlockPos pos, Direction side) {
        return false;
    }

    /** Creates, updates or removes the relay storage of the block (E180); only blocks that support one do something. */
    protected void syncRelay(ServerLevel level, BlockPos pos, BlockState state) {
    }

    /** One bit per type and port side that has a storage of that type. */
    private int portSignature(Level level, BlockPos pos, BlockState state) {
        int mask = 0;
        int bit = 0;
        for (TransportType type : types) {
            for (Direction side : Sides.ALL) {
                Connection connection = connection(state, side);
                BlockPos neighbour = pos.relative(side);
                if ((connection == Connection.SOURCE || connection == Connection.TARGET)
                        && level.hasChunkAt(neighbour) && Ports.find(type, level, neighbour, side.getOpposite()) != null) {
                    mask |= 1 << bit;
                }
                bit++;
            }
        }
        return mask;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
                                boolean isMoving) {
        if (!level.isClientSide) {
            refresh(level, pos);
        }
    }

    // Network and tick

    /**
     * Placement.
     * <ul>
     *   <li>Registers the node in the network of each type.</li>
     *   <li>Signal block: updates the network signal.</li>
     *   <li>Ticking block: schedules a tick.</li>
     *   <li>Newly placed non-ticking block: schedules a tick after 1 game tick.</li>
     * </ul>
     */
    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (level instanceof ServerLevel server) {
            LevelNetworks.get(server).setUniversal(pos, universal());
            syncGraph(server, pos, state, true);
            if (signal) {
                Signals.update(server, LevelNetworks.get(server), pos);
            }
            if (needsTick(state)) {
                server.scheduleTick(pos, this, startDelay(level, LevelNetworks.get(server), pos, state));
            } else if (!oldState.is(this)) {
                // Initial check
                server.scheduleTick(pos, this, 1);
            }
        }
    }

    /**
     * Removal (block replaced by another block).
     * <ul>
     *   <li>Removes the node and throughput per type.</li>
     *   <li>Clears modes, frequency, severed sides, settings and signal output.</li>
     *   <li>Drops the installed upgrades.</li>
     * </ul>
     */
    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            LevelNetworks networks = LevelNetworks.get(server);
            for (TransportType type : types) {
                networks.remove(type, pos);
                networks.clearThroughput(type, pos);
            }
            if (this instanceof CoderBlock) {
                WirelessRegistry.get(server).unregister(server, pos);
            }
            networks.setUniversal(pos, false);
            networks.clearSevered(pos);
            networks.clearSettings(pos);
            networks.setSignalOutput(pos, 0);
            // Upgrade drops
            int[] installed = networks.takeUpgrades(pos);
            for (UpgradeType upgrade : UpgradeType.VALUES) {
                int count = installed[upgrade.ordinal()];
                if (count > 0) {
                    Block.popResource(level, pos, ModItems.stack(upgrade, count));
                }
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /**
     * Tick.
     * <ul>
     *   <li>1. Waits for the next tick when the work budget of the server tick is spent.</li>
     *   <li>2. Refreshes the state: on every tick for redstone, otherwise every refresh interval; also registers the
     *       node when a type is not registered in the network.</li>
     *   <li>3. Stops when the block does not need a tick.</li>
     *   <li>4. Non-signal block: runs the transfer.</li>
     *   <li>5. Schedules the next tick: regular interval, longer while the source moves nothing.</li>
     * </ul>
     */
    @Override
    @SuppressWarnings("deprecation")
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        WorkBudget.begin(level.getServer());
        if (WorkBudget.exhausted()) {
            level.scheduleTick(pos, this, 1, TickPriority.HIGH);
            return;
        }
        LevelNetworks networks = LevelNetworks.get(level);
        if (universal()) {
            networks.setUniversal(pos, true);
        }
        if (!signal) {
            int rest = networks.restTicks(pos, level.getGameTime());
            if (rest > 0) {
                level.scheduleTick(pos, this, rest);
                return;
            }
        }
        if (signal || networks.refreshDue(pos, level.getGameTime())) {
            refresh(level, pos, false);
            BlockState refreshed = level.getBlockState(pos);
            if (refreshed.getBlock() != this) {
                return;
            }
            for (TransportType type : types) {
                if (!networks.isRegistered(type, pos)) {
                    syncGraph(level, pos, refreshed, true);
                    break;
                }
            }
        }
        BlockState current = level.getBlockState(pos);
        if (current.getBlock() != this || !needsTick(current)) {
            return;
        }
        if (signal) {
            level.scheduleTick(pos, this, tickInterval(level, networks, pos, current));
            return;
        }
        long moved = Transport.run(level, networks, pos, current, this);
        if (moved == 0 && WorkBudget.exhausted()) {
            level.scheduleTick(pos, this, 1, TickPriority.HIGH);
            return;
        }
        long now = level.getGameTime();
        int retry = networks.takeRetry(pos, now);
        int delay = networks.nextDelay(pos, moved > 0 || retry > 0, tickInterval(level, networks, pos, current), now,
                directionless());
        level.scheduleTick(pos, this, retry > 0 ? Math.min(delay, retry) : delay);
    }

    // Wrench

    /**
     * Side targeted by a wrench click.
     * <ul>
     *   <li>Among the non-link sides with an inventory (including switched-off ones): the side closest to the hit point.</li>
     *   <li>No such side: the clicked face.</li>
     * </ul>
     */
    public Direction pickSide(Level level, BlockPos pos, BlockState state, Vec3 hit, Direction clickedFace) {
        Direction best = guiSide(level, pos, state, hit);
        return best != null ? best : clickedFace;
    }

    /**
     * Side a wrench click means.
     * <ul>
     *   <li>The click hit an arm (a link or a port): the side of that arm, wherever on the arm it landed.</li>
     *   <li>The click hit the core on the face of a severed side: that side, so that it can be reconnected.</li>
     *   <li>Otherwise as {@link #pickSide}.</li>
     * </ul>
     */
    public Direction wrenchSide(Level level, BlockPos pos, BlockState state, Vec3 hit, Direction clickedFace) {
        int arm = io.github.fishgames.vectrum.core.util.ArmPicker.armSide(hit.x - pos.getX() - 0.5,
                hit.y - pos.getY() - 0.5, hit.z - pos.getZ() - 0.5, clickedFace.getAxis().ordinal(),
                clickedFace.getAxisDirection().getStep());
        if (arm >= 0) {
            Direction side = Direction.from3DDataValue(arm);
            if (connection(state, side) != Connection.NONE) {
                return side;
            }
        }
        if (level instanceof ServerLevel server && LevelNetworks.get(server).isSevered(pos, clickedFace)) {
            return clickedFace;
        }
        return pickSide(level, pos, state, hit, clickedFace);
    }

    /** Non-link side with an inventory closest to the hit point, or {@code null} when there is none. */
    public Direction guiSide(Level level, BlockPos pos, BlockState state, Vec3 hit) {
        double x = hit.x - pos.getX() - 0.5;
        double y = hit.y - pos.getY() - 0.5;
        double z = hit.z - pos.getZ() - 0.5;

        Direction best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Direction side : portSides(level, pos, state)) {
            double score = x * side.getStepX() + y * side.getStepY() + z * side.getStepZ();
            if (score > bestScore) {
                bestScore = score;
                best = side;
            }
        }
        return best;
    }

    /** Non-link sides with an inventory (including switched-off ones), in {@link Sides#ALL} order. */
    public List<Direction> portSides(Level level, BlockPos pos, BlockState state) {
        List<Direction> result = new ArrayList<>();
        for (Direction side : Sides.ALL) {
            if (connection(state, side) != Connection.LINK && hasInventory(level, pos, state, side)) {
                result.add(side);
            }
        }
        return result;
    }

    public boolean hasInventory(Level level, BlockPos pos, BlockState state, Direction side) {
        if (connection(state, side) != Connection.NONE) {
            return connection(state, side) != Connection.LINK;
        }
        BlockPos neighbour = pos.relative(side);
        return level.hasChunkAt(neighbour) && portNear(level instanceof ServerLevel server
                ? LevelNetworks.get(server) : null, level, pos, side, neighbour);
    }

    /** Role after {@code current} in the wrench cycle: push, pull, off, push. */
    public EndpointMode nextRole(EndpointMode current) {
        return current.next();
    }

    /** Translation key of the role; signal blocks use the {@code _signal} variant. */
    public String roleKey(EndpointMode mode) {
        return signal && mode != EndpointMode.OFF ? mode.translationKey() + "_signal" : mode.translationKey();
    }

    /** Stores the role of a side and refreshes the block. */
    public void setRole(ServerLevel level, BlockPos pos, Direction side, EndpointMode mode) {
        LevelNetworks.get(level).setMode(pos, side, mode);
        refresh(level, pos);
    }

    /**
     * Sets or clears the manually severed flag of a link side. When the neighbour at that side is a matching
     * {@link NetworkBlock}, the flag is set symmetrically on its opposite-facing side too, so the two blocks agree on
     * the link. Refreshes both blocks afterwards so the network graph and the rendered state pick up the change.
     */
    private void setSevered(ServerLevel level, BlockPos pos, Direction side, boolean severed) {
        LevelNetworks networks = LevelNetworks.get(level);
        networks.setSevered(pos, side, severed);
        BlockPos neighbourPos = pos.relative(side);
        if (NetworkBlock.connectsAny(level.getBlockState(neighbourPos), types)) {
            networks.setSevered(neighbourPos, side.getOpposite(), severed);
        }
        refresh(level, pos);
        if (level.getBlockState(neighbourPos).getBlock() instanceof ConduitBlock neighbourConduit) {
            neighbourConduit.refresh(level, neighbourPos);
        }
    }

    /**
     * Wrench click.
     * <ul>
     *   <li>Link side: severs it from its neighbour so the two networks no longer merge here.</li>
     *   <li>Previously severed side: reconnects it.</li>
     *   <li>Side without inventory: sends the no-inventory message.</li>
     *   <li>Otherwise: advances the role of the side and sends the role message.</li>
     * </ul>
     */
    public void onWrench(Level level, BlockPos pos, Player player, Direction side) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        Component sideName = Component.translatable("direction.vectrum." + side.getName());
        LevelNetworks networks = LevelNetworks.get(server);
        if (connection(state, side) == Connection.LINK) {
            setSevered(server, pos, side, true);
            player.displayClientMessage(Component.translatable("message.vectrum.link_severed", sideName), true);
            return;
        }
        if (networks.isSevered(pos, side)) {
            setSevered(server, pos, side, false);
            player.displayClientMessage(Component.translatable("message.vectrum.link_restored", sideName), true);
            return;
        }
        if (!hasInventory(level, pos, state, side)) {
            player.displayClientMessage(Component.translatable("message.vectrum.no_inventory"), true);
            return;
        }
        EndpointMode next = nextRole(effectiveMode(networks, level, pos, side));
        setRole(server, pos, side, next);
        player.displayClientMessage(Component.translatable("message.vectrum.endpoint_mode",
                sideName, Component.translatable(roleKey(next))), true);
    }

    /**
     * Whether a click with {@code held} in the main hand opens the screen. An empty hand and any item of other mods or
     * of the game do; the items of Vectrum itself (cables, wrench, upgrades, diagnostic tool) act on the block with
     * their own click, so they leave it to them.
     */
    public static boolean opensScreenWith(net.minecraft.world.item.ItemStack held) {
        return held.isEmpty() || !Vectrum.MOD_ID.equals(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace());
    }

    /**
     * Click on the main hand: opens the endpoint screen (see {@link #opensScreenWith}).
     * <ul>
     *   <li>Blocks without screen and clicks with an item: no action, the item handles the click.</li>
     *   <li>Cables: the side is the inventory side closest to the hit point; without one a message is sent.</li>
     * </ul>
     */
    //? if >=1.21 {
    /*@Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                            BlockHitResult hit) {
        InteractionHand hand = InteractionHand.MAIN_HAND;
    *///?} else {
    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
    //?}
        if (EndpointMenu.kindOf(state) == null || hand != InteractionHand.MAIN_HAND
                || !opensScreenWith(player.getItemInHand(hand))) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            Direction side = this instanceof CoderBlock ? hit.getDirection()
                    : guiSide(level, pos, state, hit.getLocation());
            if (side == null) {
                player.displayClientMessage(Component.translatable("message.vectrum.no_inventory"), true);
            } else {
                if (channels()) {
                    LevelNetworks.get(server).setUniversal(pos, universal());
                    PipeMenu.open(serverPlayer, server, pos, side);
                } else {
                    EndpointMenu.open(serverPlayer, server, pos, side);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // Redstone output

    /** Signal blocks with at least one output side. */
    @Override
    @SuppressWarnings("deprecation")
    public boolean isSignalSource(BlockState state) {
        return signal && maskOf(state, Connection.TARGET) != 0;
    }

    /**
     * Network signal on output sides of signal blocks, otherwise 0.
     *
     * @param direction from the reading block to this block
     */
    @Override
    @SuppressWarnings("deprecation")
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        if (!signal || !(level instanceof ServerLevel server) || connection(state, direction.getOpposite()) != Connection.TARGET) {
            return 0;
        }
        return LevelNetworks.get(server).signalOutput(pos);
    }

    // Shape

    /** Items that widen the placement/interaction shape ({@link #isExpandTrigger}); built once, lazily. */
    private static List<Item> expandTriggerItems;

    private static List<Item> expandTriggerItems() {
        List<Item> items = expandTriggerItems;
        if (items == null) {
            List<Item> built = new ArrayList<>(List.of(ModItems.WRENCH.get(), ModItems.ITEM_PIPE.get(),
                    ModItems.FLUID_PIPE.get(), ModItems.ENERGY_CABLE.get(), ModItems.REDSTONE_CABLE.get(),
                    ModItems.UNIVERSAL_PIPE.get(), ModItems.NETWORK_CABLE.get(), ModItems.CODER.get(),
                    ModItems.WIRELESS_TRANSPORTER.get()));
            if (ModItems.GAS_PIPE != null) {
                built.add(ModItems.GAS_PIPE.get());
            }
            if (ModItems.SOURCE_PIPE != null) {
                built.add(ModItems.SOURCE_PIPE.get());
            }
            if (ModItems.HEAT_PIPE != null) {
                built.add(ModItems.HEAT_PIPE.get());
            }
            items = List.copyOf(built);
            expandTriggerItems = items;
        }
        return items;
    }

    /** Whether the clicking entity holds the wrench, a cable, a coder or a wireless transporter. */
    private static boolean isExpandTrigger(CollisionContext context) {
        for (Item item : expandTriggerItems()) {
            if (context.isHoldingItem(item)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Placement/interaction shape: decides what the crosshair hits here, so it governs opening the port screen, the
     * wrench, and targeting through or against this block while placing or breaking something else.
     * <ul>
     *   <li>No {@link #expandedSelectionSpec} (universal pipe, item endpoint): always {@link #selectionSpec}.</li>
     *   <li>Otherwise: {@link #expandedSelectionSpec} while the wrench, a cable, a coder or a wireless transporter is held
     *       ({@link #isExpandTrigger}), so the network stays easy to extend; {@link #selectionSpec} (matching the
     *       rendered model) the rest of the time, so an empty hand or an unrelated item can click past the cable.</li>
     * </ul>
     */
    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int key = armMask(state);
        if (expandedSelectionSpec != null && isExpandTrigger(context)) {
            return expandedSelectionShapes.computeIfAbsent(key, expandedSelectionSpec::build);
        }
        return selectionShapes.computeIfAbsent(key, selectionSpec::build);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return collisionShapes.computeIfAbsent(armMask(state), collisionSpec::build);
    }
}
