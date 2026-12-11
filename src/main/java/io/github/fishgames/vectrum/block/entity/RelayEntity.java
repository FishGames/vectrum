package io.github.fishgames.vectrum.block.entity;

import io.github.fishgames.vectrum.block.ConduitBlock;
import io.github.fishgames.vectrum.block.EndpointMode;
import io.github.fishgames.vectrum.core.config.VectrumConfig;
import io.github.fishgames.vectrum.core.network.Network;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.util.EnergySplit;
import io.github.fishgames.vectrum.logistics.EnergyFlow;
import io.github.fishgames.vectrum.logistics.Target;
import io.github.fishgames.vectrum.logistics.WorkBudget;
import io.github.fishgames.vectrum.registry.ModBlockEntities;
import io.github.fishgames.vectrum.transfer.Port;
import io.github.fishgames.vectrum.transfer.RunLimit;
import io.github.fishgames.vectrum.world.LevelNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
//? if >=1.21 {
/*import net.minecraft.core.HolderLookup;
*///?}
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Energy storage of a cable at a contact with a block that pushes energy by itself (E180), for example a Flux Networks
 * point: it reports neither "can extract" nor "can receive", so a cable cannot pull from it. The cable offers this
 * entity as its own storage on that side instead. It holds nothing (stored 0, capacity 0, can receive): what the
 * neighbour pushes into it is passed on at once to the receivers of the cable's network, split evenly, up to the
 * throughput of the side per tick. Nothing flows back to the sender.
 * <p>
 * The entity has no ticker. It is created and removed by the cable block when it looks around ({@code syncRelay}); the
 * loaders expose {@link #receive} as the energy capability of the cable.
 */
public class RelayEntity extends BlockEntity {
    /** One bit per side that offers the storage. */
    private int mask;
    /** Channel of each side whose pull role the storage stands in for. */
    private final int[] channels = new int[6];
    private final long[] usedAt = new long[6];
    private final long[] used = new long[6];

    public RelayEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RELAY.get(), pos, state);
        Arrays.fill(usedAt, -1);
    }

    /** Whether the block entity at the position is a relay storage (such a block is never a port of another cable). */
    public static boolean isRelay(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof RelayEntity;
    }

    /** Whether the side offers the storage. */
    public boolean covers(Direction side) {
        return side != null && (mask & (1 << side.get3DDataValue())) != 0;
    }

    public int mask() {
        return mask;
    }

    /** Sets the sides that offer the storage and the channel behind each. */
    public void configure(int newMask, int[] newChannels) {
        boolean changed = newMask != mask || !Arrays.equals(newChannels, channels);
        mask = newMask;
        System.arraycopy(newChannels, 0, channels, 0, 6);
        if (changed) {
            setChanged();
        }
    }

    /**
     * Takes energy pushed into the cable at {@code side} and hands it to the receivers of the network.
     *
     * @param simulate only report how much would be taken
     * @return the energy taken
     */
    public long receive(Direction side, long amount, boolean simulate) {
        if (amount <= 0 || !covers(side) || !(level instanceof ServerLevel server)
                || !(getBlockState().getBlock() instanceof ConduitBlock block)) {
            return 0;
        }
        LevelNetworks networks = LevelNetworks.get(server);
        int index = side.get3DDataValue();
        int channel = channels[index];
        // The role may have been changed since the block looked around
        if (networks.channelRole(block, server, worldPosition, side, channel, TransportType.ENERGY)
                != EndpointMode.SOURCE) {
            return 0;
        }
        long now = server.getGameTime();
        if (usedAt[index] != now) {
            usedAt[index] = now;
            used[index] = 0;
        }
        long budget = Math.min(amount, networks.throughput(TransportType.ENERGY, worldPosition, side, channel)
                - used[index]);
        if (budget <= 0) {
            return 0;
        }
        Network network = networks.networkAt(TransportType.ENERGY, worldPosition);
        if (network == null) {
            return 0;
        }
        List<List<Target>> groups = networks.reachableGroups(server, TransportType.ENERGY, network);
        if (groups.isEmpty()) {
            return 0;
        }
        WorkBudget.begin(server.getServer());
        RunLimit.start(VectrumConfig.get().runBudgetMicros());

        BlockPos sender = worldPosition.relative(side);
        List<Target> candidates = EnergyFlow.flatten(groups);
        int count = candidates.size();
        Target[] chosen = new Target[count];
        Port[] ports = new Port[count];
        long[] needs = new long[count];
        Map<Target, Port> cache = new IdentityHashMap<>();
        int found = 0;
        for (Target target : candidates) {
            long cap = EnergyFlow.cap(server, networks, worldPosition, side, channel, target, sender, now, budget);
            if (cap <= 0) {
                continue;
            }
            Port port = EnergyFlow.port(target, cache);
            long need = port == null ? 0 : Math.min(cap, port.acceptable(cap));
            if (need <= 0) {
                if (!simulate) {
                    networks.noteMiss(TransportType.ENERGY, worldPosition, side, channel, target, now);
                }
                continue;
            }
            chosen[found] = target;
            ports[found] = port;
            needs[found] = need;
            found++;
        }
        long moved = 0;
        if (found > 0) {
            long[] shares = EnergySplit.split(budget, Arrays.copyOf(needs, found));
            for (int i = 0; i < found; i++) {
                if (shares[i] <= 0) {
                    continue;
                }
                if (simulate) {
                    moved += shares[i];
                    continue;
                }
                if (RunLimit.expired()) {
                    break;
                }
                long got = ports[i].insert(shares[i]);
                RunLimit.progress();
                if (got > 0) {
                    moved += got;
                    EnergyFlow.delivered(networks, TransportType.ENERGY, worldPosition, side, channel, chosen[i], now,
                            got);
                }
            }
        }
        if (!simulate) {
            used[index] += moved;
            networks.noteTransfer(worldPosition, side, channel, TransportType.ENERGY, now, budget, moved);
        }
        return moved;
    }

    private void write(CompoundTag tag) {
        tag.putInt("mask", mask);
        tag.putIntArray("channels", channels);
    }

    private void read(CompoundTag tag) {
        mask = tag.getInt("mask");
        int[] stored = tag.getIntArray("channels");
        for (int i = 0; i < 6; i++) {
            channels[i] = i < stored.length ? Math.max(0, stored[i]) : 0;
        }
    }

    //? if >=1.21 {
    /*@Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        read(tag);
    }
    *///?} else {
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        write(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        read(tag);
    }
    //?}
}
