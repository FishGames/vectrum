package io.github.fishgames.vectrum.platform.forge;

import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The energy port against a storage that behaves like Mekanism: amounts below 3 FE are rounded down to nothing. */
class ForgeEnergyPortTest {
    /** Gives and takes in FE, but returns 0 for requests below 3 FE (1 FE is 2.5 J, which Mekanism rounds away). */
    private static final class Rounding implements IEnergyStorage {
        private final EnergyStorage inner;

        Rounding(int capacity, int energy, boolean give) {
            this(capacity, energy, !give, give);
        }

        Rounding(int capacity, int energy, boolean receive, boolean extract) {
            inner = new EnergyStorage(capacity, receive ? capacity : 0, extract ? capacity : 0, energy);
        }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            return max < 3 ? 0 : inner.receiveEnergy(max, simulate);
        }

        @Override
        public int extractEnergy(int max, boolean simulate) {
            return max < 3 ? 0 : inner.extractEnergy(max, simulate);
        }

        @Override
        public int getEnergyStored() {
            return inner.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return inner.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return inner.canExtract();
        }

        @Override
        public boolean canReceive() {
            return inner.canReceive();
        }
    }

    @Test
    void aFullStorageWithRoundingCanGive() {
        assertTrue(new ForgeEnergyPort(new Rounding(100_000, 50_000, true)).canGive(id -> true));
    }

    @Test
    void anEmptyOrTakeOnlyStorageCannotGive() {
        assertFalse(new ForgeEnergyPort(new Rounding(100_000, 0, true)).canGive(id -> true));
        assertFalse(new ForgeEnergyPort(new Rounding(100_000, 50_000, false)).canGive(id -> true));
    }

    @Test
    void energyMovesFromTheFullToTheEmptyStorage() {
        Rounding full = new Rounding(100_000, 50_000, true);
        Rounding empty = new Rounding(100_000, 0, false);

        long moved = new ForgeEnergyPort(full).moveTo(new ForgeEnergyPort(empty), 2_000, id -> true);

        assertEquals(2_000, moved);
        assertEquals(48_000, full.getEnergyStored());
        assertEquals(2_000, empty.getEnergyStored());
    }

    /** A face like Mekanism's wrapper: both flags are true, but the side configuration lets only one direction through. */
    private static final class OneWayFace implements IEnergyStorage {
        private final Rounding inner;
        private final boolean gives;

        OneWayFace(int capacity, int energy, boolean gives) {
            this.inner = new Rounding(capacity, energy, true, true);
            this.gives = gives;
        }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            return gives ? 0 : inner.receiveEnergy(max, simulate);
        }

        @Override
        public int extractEnergy(int max, boolean simulate) {
            return gives ? inner.extractEnergy(max, simulate) : 0;
        }

        @Override
        public int getEnergyStored() {
            return inner.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return inner.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }

    @Test
    void oneWayFacesAreNotBalancedToEqualFillLevels() {
        // giver 50 % full, taker 60 % full: balancing would move nothing, but the giver only gives and the taker only takes
        OneWayFace giver = new OneWayFace(100_000, 50_000, true);
        OneWayFace taker = new OneWayFace(100_000, 60_000, false);

        long moved = new ForgeEnergyPort(giver).moveTo(new ForgeEnergyPort(taker), 2_000, id -> true);

        assertEquals(2_000, moved);
        assertEquals(48_000, giver.getEnergyStored());
        assertEquals(62_000, taker.getEnergyStored());
    }

    @Test
    void realBatteriesAreStillBalanced() {
        Rounding fuller = new Rounding(100_000, 80_000, true, true);
        Rounding emptier = new Rounding(100_000, 20_000, true, true);
        ForgeEnergyPort port = new ForgeEnergyPort(fuller);

        long first = port.moveTo(new ForgeEnergyPort(emptier), 100_000, id -> true);
        long second = port.moveTo(new ForgeEnergyPort(emptier), 100_000, id -> true);

        assertEquals(30_000, first);
        assertEquals(0, second);
        assertEquals(50_000, fuller.getEnergyStored());
        assertEquals(50_000, emptier.getEnergyStored());
    }
}
