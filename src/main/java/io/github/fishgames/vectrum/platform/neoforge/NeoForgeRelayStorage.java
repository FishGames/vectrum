package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.block.entity.RelayEntity;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** The relay storage of one side as NeoForge energy storage: holds nothing and passes on what it receives. */
final class NeoForgeRelayStorage implements IEnergyStorage {
    private final RelayEntity relay;
    private final Direction side;

    NeoForgeRelayStorage(RelayEntity relay, Direction side) {
        this.relay = relay;
        this.side = side;
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate) {
        return (int) Math.min(Integer.MAX_VALUE, relay.receive(side, maxReceive, simulate));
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
        return relay.covers(side);
    }
}
