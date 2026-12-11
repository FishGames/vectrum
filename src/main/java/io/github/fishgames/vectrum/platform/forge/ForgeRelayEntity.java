package io.github.fishgames.vectrum.platform.forge;

import io.github.fishgames.vectrum.block.entity.RelayEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** The relay storage with its Forge energy capability. */
public final class ForgeRelayEntity extends RelayEntity {
    @SuppressWarnings("unchecked")
    private final LazyOptional<IEnergyStorage>[] handlers = new LazyOptional[6];

    public ForgeRelayEntity(BlockPos pos, BlockState state) {
        super(pos, state);
        for (Direction side : Direction.values()) {
            Side storage = new Side(side);
            handlers[side.get3DDataValue()] = LazyOptional.of(() -> storage);
        }
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY && side != null && covers(side)) {
            return handlers[side.get3DDataValue()].cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (LazyOptional<IEnergyStorage> handler : handlers) {
            handler.invalidate();
        }
    }

    /** Holds nothing and passes on what it receives. */
    private final class Side implements IEnergyStorage {
        private final Direction side;

        private Side(Direction side) {
            this.side = side;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return (int) Math.min(Integer.MAX_VALUE, receive(side, maxReceive, simulate));
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return 0;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
