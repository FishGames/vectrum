package io.github.fishgames.vectrum.block;

import io.github.fishgames.vectrum.block.entity.RelayEntity;
import io.github.fishgames.vectrum.core.routing.EnergyTraits;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.registry.ModBlockEntities;
import io.github.fishgames.vectrum.world.LevelNetworks;
import io.github.fishgames.vectrum.world.Sides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Cable that can carry energy and so can offer a {@link RelayEntity} (E180): on a pull side whose neighbour pushes
 * energy by itself and reports neither flag, the block gets the entity as its storage for that side. Nothing else
 * about the cable changes; the block creates and removes the entity itself, so {@link #newBlockEntity} returns nothing.
 */
public class RelayCableBlock extends CableBlock implements EntityBlock {
    public RelayCableBlock(TransportType type, Properties properties) {
        super(type, properties);
    }

    public RelayCableBlock(List<TransportType> types, Properties properties) {
        super(types, properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    @Override
    public boolean passive(Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof RelayEntity relay && relay.covers(side);
    }

    @Override
    protected void syncRelay(ServerLevel level, BlockPos pos, BlockState state) {
        LevelNetworks networks = LevelNetworks.get(level);
        BlockEntity existing = level.getBlockEntity(pos);
        RelayEntity current = existing instanceof RelayEntity relay ? relay : null;
        int mask = 0;
        int[] channels = new int[6];
        for (Direction side : Sides.ALL) {
            int index = side.get3DDataValue();
            int channel;
            if (!level.hasChunkAt(pos.relative(side))) {
                // Unloaded neighbour: the side keeps what it had
                boolean had = current != null && current.covers(side);
                channel = had ? 0 : -1;
                if (had) {
                    mask |= 1 << index;
                }
                continue;
            }
            channel = relayChannel(networks, level, pos, state, side);
            if (channel >= 0) {
                mask |= 1 << index;
                channels[index] = channel;
            }
        }
        if (mask == 0) {
            if (current != null) {
                level.removeBlockEntity(pos);
            }
            return;
        }
        if (current == null) {
            current = ModBlockEntities.RELAY.get().create(pos, state);
            if (current == null) {
                return;
            }
            level.setBlockEntity(current);
        }
        current.configure(mask, channels);
    }

    /** The pull channel of the side that the relay stands in for, or -1 when the side needs no relay. */
    private int relayChannel(LevelNetworks networks, ServerLevel level, BlockPos pos, BlockState state, Direction side) {
        if (connection(state, side) != Connection.SOURCE) {
            return -1;
        }
        EnergyTraits traits = energyTraits(level, pos, side);
        if (traits == null || !traits.needsRelay()) {
            return -1;
        }
        int channels = UpgradeEffects.channels(networks.upgrades(pos, side));
        for (int channel = 0; channel < channels; channel++) {
            if (TransportType.ENERGY.equals(channelType(networks, level, pos, side, channel))
                    && networks.channelRole(this, level, pos, side, channel, TransportType.ENERGY)
                    == EndpointMode.SOURCE) {
                return channel;
            }
        }
        return -1;
    }
}
