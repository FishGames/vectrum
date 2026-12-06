package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.util.EnergyBalance;
import io.github.fishgames.vectrum.core.util.SaturatedMath;
import io.github.fishgames.vectrum.transfer.Port;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.function.Predicate;

/** {@link Port} for energy on the Forge energy capability. Unit: FE; the filter is ignored. */
final class NeoForgeEnergyPort implements Port {
    private final IEnergyStorage storage;

    NeoForgeEnergyPort(IEnergyStorage storage) {
        this.storage = storage;
    }

    @Override
    public long moveTo(Port target, long max, Predicate<String> filter) {
        if (max <= 0 || !(target instanceof NeoForgeEnergyPort other) || other.storage == storage) {
            return 0;
        }
        if (!storage.canExtract() || !other.storage.canReceive()) {
            return 0;
        }
        int limit = SaturatedMath.clampToNonNegativeInt(max);
        if (storage.canReceive() && other.storage.canExtract()
                && storage.getEnergyStored() > 0 && other.storage.getEnergyStored() > 0) {
            // two-way storages (batteries): move towards equal fill levels instead of back and forth
            limit = SaturatedMath.clampToNonNegativeInt(EnergyBalance.limit(storage.getEnergyStored(),
                    storage.getMaxEnergyStored(), other.storage.getEnergyStored(), other.storage.getMaxEnergyStored(),
                    limit));
            if (limit <= 0) {
                return 0;
            }
        }

        // 1. probe: source offer
        int offered = storage.extractEnergy(limit, true);
        if (offered <= 0) {
            return 0;
        }
        int accepted = other.storage.receiveEnergy(offered, true);
        if (accepted <= 0) {
            return 0;
        }
        // 3. transfer
        int taken = storage.extractEnergy(accepted, false);
        if (taken <= 0) {
            return 0;
        }
        int received = other.storage.receiveEnergy(taken, false);
        if (received < taken) {
            // 4. return remainder to the source
            int back = storage.receiveEnergy(taken - received, false);
            if (back < taken - received) {
                Vectrum.LOGGER.warn("{} FE were lost during the transfer", taken - received - back);
            }
        }
        return received;
    }

    @Override
    public boolean canGive(Predicate<String> filter) {
        return storage.canExtract() && storage.extractEnergy(1, true) > 0;
    }

    @Override
    public double fillLevel() {
        int capacity = storage.getMaxEnergyStored();
        return capacity <= 0 ? 1 : (double) storage.getEnergyStored() / capacity;
    }
}
