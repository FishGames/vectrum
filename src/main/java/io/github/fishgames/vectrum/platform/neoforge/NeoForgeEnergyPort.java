package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.core.util.EnergyBalance;
import io.github.fishgames.vectrum.core.util.SaturatedMath;
import io.github.fishgames.vectrum.transfer.Port;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.function.Predicate;

/** {@link Port} for energy on the Forge energy capability. Unit: FE; the filter is ignored. */
final class NeoForgeEnergyPort implements Port {
    /** Amount in FE offered to a storage to find out whether it can give anything. */
    private static final int PROBE = 100;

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
        if (storage.getEnergyStored() > 0 && other.storage.getEnergyStored() > 0
                && takesAndGives(storage) && takesAndGives(other.storage)) {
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

    /**
     * Whether a storage really gives and takes on this face. The flags alone are not enough: Mekanism's wrapper
     * reports both for every face and the side configuration only shows when energy is offered, so a one-way face
     * would otherwise be balanced like a battery and the transfer would stop at equal fill levels.
     */
    private static boolean takesAndGives(IEnergyStorage storage) {
        return storage.canReceive() && storage.canExtract()
                && storage.receiveEnergy(PROBE, true) > 0 && storage.extractEnergy(PROBE, true) > 0;
    }

    @Override
    public boolean canGive(Predicate<String> filter) {
        if (!storage.canExtract()) {
            return false;
        }
        // Not 1 FE: storages that count in their own unit (Mekanism: 1 FE = 2.5 J) round such a small probe down to
        // nothing and would look empty. A larger probe returns what the storage can really give, at most that amount.
        return storage.extractEnergy(PROBE, true) > 0 || storage.extractEnergy(Integer.MAX_VALUE, true) > 0;
    }

    @Override
    public long acceptable(long max) {
        return max <= 0 ? 0 : storage.canReceive()
                ? storage.receiveEnergy(SaturatedMath.clampToNonNegativeInt(max), true) : 0;
    }

    @Override
    public long insert(long amount) {
        return amount <= 0 || !storage.canReceive() ? 0
                : storage.receiveEnergy(SaturatedMath.clampToNonNegativeInt(amount), false);
    }

    @Override
    public io.github.fishgames.vectrum.core.routing.EnergyTraits energyTraits() {
        return new io.github.fishgames.vectrum.core.routing.EnergyTraits(storage.canExtract(), storage.canReceive(),
                storage.getMaxEnergyStored());
    }

    @Override
    public double fillLevel() {
        int capacity = storage.getMaxEnergyStored();
        return capacity <= 0 ? 1 : (double) storage.getEnergyStored() / capacity;
    }
}
