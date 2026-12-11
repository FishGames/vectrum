package io.github.fishgames.vectrum.block;

import io.github.fishgames.vectrum.Modules;
import io.github.fishgames.vectrum.gui.PipeMenu;
import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.network.NodeKind;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.logistics.WirelessTransport;
import io.github.fishgames.vectrum.logistics.WorkBudget;
import io.github.fishgames.vectrum.transfer.Ports;
import io.github.fishgames.vectrum.registry.ModItems;
import io.github.fishgames.vectrum.world.LevelNetworks;
import io.github.fishgames.vectrum.world.Sides;
import io.github.fishgames.vectrum.world.WirelessRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.ticks.TickPriority;

import java.util.List;

/**
 * Wireless transporter block: no block entity; its networks live in the {@link WirelessRegistry}, its settings are
 * channels per side like the cables' (see {@link PipeMenu}).
 * <ul>
 *   <li>Full block; connects to cables of all quantity types and to coders as an endpoint of their networks.</li>
 *   <li>Every channel has a type and a role: <em>pull</em> sends (from the storage at the side, or the goods of the
 *       cable network at the side), <em>push</em> receives (into the storage, or into the cable network). The default
 *       is to receive.</li>
 *   <li>Transporters that share a wireless network reach each other, across dimensions; a transporter can belong to
 *       any number of networks.</li>
 *   <li>Links across dimensions need the dimension upgrade at both ends.</li>
 *   <li>Throughput per transfer and source side: {@link #UNLIMITED}; a channel can lower it with its quantity.</li>
 * </ul>
 */
public class WirelessBlock extends Block implements NetworkBlock, ChannelBlock {
    /** Transport types carried by wireless transporters. */
    public static final List<TransportType> TYPES = Modules.quantityTypes();

    /** Throughput per transfer and source side. */
    public static final long UNLIMITED = Integer.MAX_VALUE;

    /** Role of a channel that has none chosen: it receives. */
    public static final EndpointMode DEFAULT_ROLE = EndpointMode.TARGET;

    public WirelessBlock(Properties properties) {
        super(properties);
    }

    @Override
    public List<TransportType> transportTypes() {
        return TYPES;
    }

    // Network nodes

    /**
     * Registers the block as an endpoint in the layer of each type.
     * <ul>
     *   <li>Link sides: neighbours that are conduit blocks carrying the type.</li>
     *   <li>Side with an unloaded neighbour chunk keeps its registered value.</li>
     * </ul>
     *
     * @param always {@code false}: register only when the link sides differ from the network
     */
    public void syncGraph(ServerLevel level, BlockPos pos, boolean always) {
        LevelNetworks networks = LevelNetworks.get(level);
        for (TransportType type : TYPES) {
            int registered = networks.sideMask(type, pos);
            int links = 0;
            for (int i = 0; i < Sides.ALL.length; i++) {
                BlockPos neighbour = pos.relative(Sides.ALL[i]);
                if (!level.hasChunkAt(neighbour)) {
                    links |= registered & (1 << i);
                } else if (level.getBlockState(neighbour).getBlock() instanceof ConduitBlock conduit
                        && conduit.carries(type)) {
                    links |= 1 << i;
                }
            }
            if (always || !networks.matches(type, pos, NodeKind.ENDPOINT, links)) {
                networks.put(type, pos, NodeKind.ENDPOINT, links);
            }
        }
    }

    // Channels

    @Override
    public boolean channels() {
        return true;
    }

    @Override
    public LevelNetworks.Gating gating() {
        return LevelNetworks.Gating.CHANNEL;
    }

    @Override
    public boolean hasTypeChoice() {
        return true;
    }

    @Override
    public boolean isWireless() {
        return true;
    }

    @Override
    public EndpointMode defaultMode(Level level, BlockPos neighbour, TransportType type) {
        return DEFAULT_ROLE;
    }

    /**
     * Type of a channel: the chosen one, otherwise the first type the neighbour offers (a cable that carries it, or a
     * storage at the access face), otherwise the first type of the block.
     */
    @Override
    public TransportType channelType(LevelNetworks networks, Level level, BlockPos pos, Direction side, int channel) {
        String chosen = networks.settings(pos, side, channel).type();
        for (TransportType type : TYPES) {
            if (type.id().equals(chosen)) {
                return type;
            }
        }
        BlockPos neighbour = pos.relative(side);
        if (level.hasChunkAt(neighbour)) {
            Direction face = LevelNetworks.accessFace(networks.effectiveSettings(pos, side, channel, gating()), side);
            for (TransportType type : TYPES) {
                if (level.getBlockState(neighbour).getBlock() instanceof ConduitBlock conduit && conduit.carries(type)
                        || Ports.find(type, level, neighbour, face) != null) {
                    return type;
                }
            }
        }
        return TYPES.get(0);
    }

    /**
     * Whether a side that faces a cable carrying {@code type} has an enabled channel of that type with the role.
     * Such a channel connects the cable network to the wireless networks: pull passes the goods of the cable network
     * on, push offers the targets of the cable network.
     *
     * @param wanted {@link EndpointMode#SOURCE} for sending, {@link EndpointMode#TARGET} for receiving
     */
    public boolean cableChannel(LevelNetworks networks, Level level, BlockPos pos, TransportType type,
                                EndpointMode wanted) {
        for (Direction side : Sides.ALL) {
            BlockPos neighbour = pos.relative(side);
            if (!level.hasChunkAt(neighbour)
                    || !(level.getBlockState(neighbour).getBlock() instanceof ConduitBlock conduit)
                    || !conduit.carries(type)) {
                continue;
            }
            int channels = io.github.fishgames.vectrum.core.upgrade.UpgradeEffects.channels(networks.upgrades(pos, side));
            for (int channel = 0; channel < channels; channel++) {
                if (type.equals(channelType(networks, level, pos, side, channel))
                        && networks.channelRole(pos, side, channel, DEFAULT_ROLE) == wanted) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether any side has an enabled channel of {@code type} with the role: pull sends, push receives. */
    public boolean hasChannel(LevelNetworks networks, Level level, BlockPos pos, TransportType type,
                              EndpointMode wanted) {
        for (Direction side : Sides.ALL) {
            int channels = io.github.fishgames.vectrum.core.upgrade.UpgradeEffects.channels(networks.upgrades(pos, side));
            for (int channel = 0; channel < channels; channel++) {
                if (networks.channelRole(pos, side, channel, DEFAULT_ROLE) == wanted
                        && type.equals(channelType(networks, level, pos, side, channel))) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void refresh(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            syncGraph(server, pos, false);
            wake(server, pos);
        }
    }

    // Tick

    @Override
    @SuppressWarnings("deprecation")
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (level instanceof ServerLevel server) {
            WirelessRegistry.get(server).register(server, pos);
            LevelNetworks.get(server).markWireless(pos);
            syncGraph(server, pos, true);
            server.scheduleTick(pos, this, startDelay(pos));
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            WirelessRegistry.get(server).unregister(server, pos);
            LevelNetworks networks = LevelNetworks.get(server);
            for (TransportType type : TYPES) {
                networks.remove(type, pos);
            }
            networks.clearSettings(pos);
            networks.unmarkWireless(pos);
            int[] installed = networks.takeUpgrades(pos);
            for (UpgradeType upgrade : UpgradeType.VALUES) {
                if (installed[upgrade.ordinal()] > 0) {
                    Block.popResource(level, pos, ModItems.stack(upgrade, installed[upgrade.ordinal()]));
                }
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    /** Updates the link sides; the caches are cleared only when the link sides or the sides with a storage changed. */
    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
                                boolean isMoving) {
        if (level instanceof ServerLevel server) {
            syncGraph(server, pos, false);
            LevelNetworks networks = LevelNetworks.get(server);
            networks.notePorts(pos, portMask(server, pos));
            networks.wakeIdle(pos);
        }
    }

    /** One bit per type and side that has a storage. */
    private static int portMask(ServerLevel level, BlockPos pos) {
        int mask = 0;
        int bit = 0;
        for (TransportType type : TYPES) {
            for (net.minecraft.core.Direction side : Sides.ALL) {
                BlockPos neighbour = pos.relative(side);
                if (level.hasChunkAt(neighbour) && Ports.find(type, level, neighbour, side.getOpposite()) != null) {
                    mask |= 1 << bit;
                }
                bit++;
            }
        }
        return mask;
    }

    /**
     * Tick.
     * <ul>
     *   <li>Registers missing network nodes.</li>
     *   <li>Waits for the next tick when the work budget of the server tick is spent.</li>
     *   <li>Runs the wireless transfer.</li>
     *   <li>Schedules the next tick when the block sends: regular interval, longer while nothing is moved.</li>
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
        networks.markWireless(pos);
        int rest = networks.restTicks(pos, level.getGameTime());
        if (rest > 0) {
            level.scheduleTick(pos, this, rest);
            return;
        }
        if (networks.refreshDue(pos, level.getGameTime())) {
            syncGraph(level, pos, false);
        }
        long moved = WirelessTransport.run(level, networks, pos, this);
        if (moved == WirelessTransport.NOT_SENDING) {
            return;
        }
        if (moved == 0 && WorkBudget.exhausted()) {
            level.scheduleTick(pos, this, 1, TickPriority.HIGH);
            return;
        }
        int interval = VectrumConfig.get().wirelessInterval();
        long now = level.getGameTime();
        int retry = networks.takeRetry(pos, now);
        int delay = networks.nextDelay(pos, moved > 0 || retry > 0, interval, now);
        level.scheduleTick(pos, this, retry > 0 ? Math.min(delay, retry) : delay);
    }

    /** Schedules a tick unless one is already scheduled. */
    public void wake(ServerLevel level, BlockPos pos) {
        LevelNetworks.get(level).wakeIdle(pos);
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) {
            level.scheduleTick(pos, this, startDelay(pos));
        }
    }

    private static int startDelay(BlockPos pos) {
        int interval = VectrumConfig.get().wirelessInterval();
        return interval + WorkBudget.phase(pos, interval);
    }

    /** Click on the main hand (not with a Vectrum item): opens the screen of the clicked face. */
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
        if (hand != InteractionHand.MAIN_HAND || !ConduitBlock.opensScreenWith(player.getItemInHand(hand))) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            PipeMenu.open(serverPlayer, server, pos, hit.getDirection());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
