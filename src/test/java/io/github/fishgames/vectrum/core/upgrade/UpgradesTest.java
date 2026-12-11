package io.github.fishgames.vectrum.core.upgrade;

import io.github.fishgames.vectrum.core.network.BlockCoord;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UpgradesTest {
    private static final BlockCoord A = new BlockCoord("minecraft:overworld", 0, 0, 0);

    @Test
    void emptyHasNothingAndDefaultEffects() {
        Upgrades none = Upgrades.EMPTY;

        assertTrue(none.isEmpty());
        assertEquals(0, none.total());
        assertEquals(8, UpgradeEffects.amount("vectrum:item", none));
        assertEquals(40, UpgradeEffects.interval(none));
        assertEquals(1, UpgradeEffects.maxTypes(none));
        assertFalse(UpgradeEffects.smartUnlocked(none));
    }

    @Test
    void countsAreClampedToTheMaximumOfEachType() {
        Upgrades u = Upgrades.EMPTY.with(UpgradeType.TIER, 99).with(UpgradeType.SMART, 5).with(UpgradeType.CHANNEL, -3);

        assertEquals(UpgradeType.TIERS, u.count(UpgradeType.TIER));
        assertEquals(1, u.count(UpgradeType.SMART));
        assertEquals(0, u.count(UpgradeType.CHANNEL));
        assertEquals(0, u.freeSlots(UpgradeType.SMART));
    }

    @Test
    void allZeroCollapsesToTheSharedEmptyInstance() {
        Upgrades u = Upgrades.EMPTY.with(UpgradeType.TIER, 2).with(UpgradeType.TIER, 0);

        assertSame(Upgrades.EMPTY, u);
        assertSame(Upgrades.EMPTY, Upgrades.of(new int[]{0, 0}));
    }

    @Test
    void theTiersStepTheItemAmountsUp() {
        long[] expected = {8, 16, 64, 256, 10_000};
        for (int tier = 0; tier <= UpgradeType.TIERS; tier++) {
            assertEquals(expected[tier], UpgradeEffects.amount("vectrum:item", Upgrades.EMPTY.with(UpgradeType.TIER, tier)));
        }
    }

    @Test
    void theTiersShortenTheIntervalAndAddItemTypes() {
        int[] interval = {40, 20, 10, 5, 1};
        int[] types = {1, 1, 1, 2, 8};
        for (int tier = 0; tier <= UpgradeType.TIERS; tier++) {
            Upgrades u = Upgrades.EMPTY.with(UpgradeType.TIER, tier);
            assertEquals(interval[tier], UpgradeEffects.interval(u));
            assertEquals(types[tier], UpgradeEffects.maxTypes(u));
        }
    }

    @Test
    void maximums() {
        assertEquals(4, UpgradeType.TIER.maxCount());
        assertEquals(64, UpgradeType.BASE.maxCount());
        assertEquals(1, UpgradeType.SMART.maxCount());
        assertEquals(8, UpgradeType.CHANNEL.maxCount());
    }

    @Test
    void aTierAndLeftoverBasesExcludeEachOther() {
        Upgrades bases = Upgrades.EMPTY.with(UpgradeType.BASE, 12);
        Upgrades tier = bases.with(UpgradeType.TIER, 2);

        assertEquals(12, bases.count(UpgradeType.BASE));
        assertEquals(0, tier.count(UpgradeType.BASE));
        assertEquals(2, tier.count(UpgradeType.TIER));
        assertEquals(0, tier.with(UpgradeType.BASE, 3).count(UpgradeType.TIER));
        assertEquals(0, Upgrades.of(new int[]{2, 5}).count(UpgradeType.BASE));
    }

    @Test
    void leftoverBasesDoNothing() {
        Upgrades bases = Upgrades.EMPTY.with(UpgradeType.BASE, 40);

        assertEquals(8, UpgradeEffects.amount("vectrum:item", bases));
        assertEquals(40, UpgradeEffects.interval(bases));
        assertEquals(1, UpgradeEffects.maxTypes(bases));
    }

    @Test
    void storedArraysRoundTripAndTolerateGarbage() {
        Upgrades u = Upgrades.EMPTY.with(UpgradeType.TIER, 2).with(UpgradeType.SMART, 1);

        assertEquals(u, Upgrades.of(u.toArray()));
        assertEquals(UpgradeType.TIERS, Upgrades.of(new int[]{1000}).count(UpgradeType.TIER));
        assertEquals(0, Upgrades.of(new int[]{-5, -5}).total());
    }

    @Test
    void tableKeepsSetsPerSlotAndTakesThemBack() {
        UpgradeTable table = new UpgradeTable();
        Upgrades filter = Upgrades.EMPTY.with(UpgradeType.SMART, 1);
        Upgrades tier = Upgrades.EMPTY.with(UpgradeType.TIER, 2);

        assertFalse(table.set(A, 0, Upgrades.EMPTY));
        assertTrue(table.set(A, 0, filter));
        assertFalse(table.set(A, 0, filter));
        assertTrue(table.set(A, 3, tier));
        assertEquals(1, table.size());
        assertEquals(filter, table.get(A, 0));
        assertEquals(tier, table.get(A, 3));
        assertTrue(table.get(A, 1).isEmpty());

        int[] taken = table.take(A);
        assertEquals(1, taken[UpgradeType.SMART.ordinal()]);
        assertEquals(2, taken[UpgradeType.TIER.ordinal()]);
        assertEquals(0, table.size());
        assertTrue(table.get(A, 0).isEmpty());
    }

    @Test
    void tableDropsBlockWhenLastSetIsCleared() {
        UpgradeTable table = new UpgradeTable();
        table.set(A, UpgradeTable.BLOCK, Upgrades.EMPTY.with(UpgradeType.DIMENSION, 1));

        assertEquals(1, table.size());
        assertTrue(table.set(A, UpgradeTable.BLOCK, Upgrades.EMPTY));
        assertEquals(0, table.size());
    }

    @Test
    void typeIdsRoundTrip() {
        for (UpgradeType type : UpgradeType.VALUES) {
            assertEquals(type, UpgradeType.byId(type.id()));
        }
        assertEquals(null, UpgradeType.byId("nope"));
    }

    @Test
    void tierNamesRoundTrip() {
        for (int tier = 1; tier <= UpgradeType.TIERS; tier++) {
            assertEquals(tier, UpgradeType.tierByName(UpgradeType.TIER_NAMES[tier - 1]));
        }
        assertEquals(0, UpgradeType.tierByName("copper"));
    }

    @Test
    void dimensionUpgradeIsWirelessOnly() {
        assertTrue(UpgradeType.DIMENSION.wireless());
        for (UpgradeType type : UpgradeType.VALUES) {
            assertEquals(type == UpgradeType.DIMENSION, type.wireless());
        }
    }

    @Test
    void performanceUpgradesDoNotFitTheWirelessTransporter() {
        assertFalse(UpgradeType.TIER.fits(UpgradeType.Kind.WIRELESS));
        assertTrue(UpgradeType.TIER.fits(UpgradeType.Kind.CHANNEL_CABLE));
        assertTrue(UpgradeType.TIER.fits(UpgradeType.Kind.LEGACY_CABLE));
    }

    @Test
    void crossDimensionLinkNeedsBothEnds() {
        Upgrades with = Upgrades.EMPTY.with(UpgradeType.DIMENSION, 1);

        assertTrue(UpgradeEffects.canLink(true, Upgrades.EMPTY, Upgrades.EMPTY));
        assertFalse(UpgradeEffects.canLink(false, Upgrades.EMPTY, Upgrades.EMPTY));
        assertFalse(UpgradeEffects.canLink(false, with, Upgrades.EMPTY));
        assertFalse(UpgradeEffects.canLink(false, Upgrades.EMPTY, with));
        assertTrue(UpgradeEffects.canLink(false, with, with));
    }
}
