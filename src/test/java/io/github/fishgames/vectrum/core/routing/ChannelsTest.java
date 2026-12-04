package io.github.fishgames.vectrum.core.routing;

import io.github.fishgames.vectrum.core.network.BlockCoord;
import io.github.fishgames.vectrum.core.network.Direction;
import io.github.fishgames.vectrum.core.upgrade.UpgradeEffects;
import io.github.fishgames.vectrum.core.upgrade.UpgradeType;
import io.github.fishgames.vectrum.core.upgrade.Upgrades;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChannelsTest {
    private static final BlockCoord A = new BlockCoord("minecraft:overworld", 0, 0, 0);

    @Test
    void channelsOfASideAreIndependent() {
        PortSettingsTable table = new PortSettingsTable();
        PortKey first = new PortKey(A, Direction.NORTH, 0), third = new PortKey(A, Direction.NORTH, 2);
        table.set(third, PortSettings.DEFAULT.withPriority(7).withQuantity(16).withDelay(40));

        assertEquals(0, table.get(first).priority());
        assertEquals(7, table.get(third).priority());
        assertEquals(16, table.get(third).quantity());
        assertEquals(40, table.get(third).delay());
        assertEquals(0, table.get(new PortKey(A, Direction.SOUTH, 2)).priority());
    }

    @Test
    void portIndexIsUniquePerSideAndChannel() {
        boolean[] seen = new boolean[PortKey.PER_BLOCK];
        for (int side = 0; side < Direction.VALUES.length; side++) {
            for (int channel = 0; channel < PortKey.CHANNELS; channel++) {
                int index = PortKey.index(side, channel);
                assertFalse(seen[index]);
                seen[index] = true;
            }
        }
    }

    @Test
    void onlyTheFirstChannelIsOnByDefault() {
        PortSettings settings = PortSettings.DEFAULT;
        assertTrue(settings.enabled(0));
        for (int channel = 1; channel < PortKey.CHANNELS; channel++) {
            assertFalse(settings.enabled(channel));
        }
        assertTrue(settings.withEnabled(true, 4).enabled(4));
        assertFalse(settings.withEnabled(false, 0).enabled(0));
    }

    @Test
    void channelUpgradesUnlockOneChannelEach() {
        Upgrades none = Upgrades.EMPTY;
        assertEquals(1, UpgradeEffects.channels(none));
        assertEquals(4, UpgradeEffects.channels(none.with(UpgradeType.CHANNEL, 3)));
        assertEquals(PortKey.CHANNELS, UpgradeEffects.channels(none.with(UpgradeType.CHANNEL, UpgradeType.CHANNEL.maxCount())));
        assertFalse(UpgradeEffects.smartUnlocked(none));
        assertTrue(UpgradeEffects.smartUnlocked(none.with(UpgradeType.SMART, 1)));
    }

    @Test
    void upgradeKindsDecideWhichUpgradesFit() {
        for (UpgradeType type : new UpgradeType[]{UpgradeType.THROUGHPUT, UpgradeType.SPEED, UpgradeType.TYPES}) {
            assertTrue(type.fits(UpgradeType.Kind.LEGACY_CABLE));
            assertTrue(type.fits(UpgradeType.Kind.CHANNEL_CABLE));
            assertFalse(type.fits(UpgradeType.Kind.WIRELESS));
        }
        assertTrue(UpgradeType.SMART.fits(UpgradeType.Kind.CHANNEL_CABLE));
        assertFalse(UpgradeType.SMART.fits(UpgradeType.Kind.LEGACY_CABLE));
        assertTrue(UpgradeType.CHANNEL.fits(UpgradeType.Kind.CHANNEL_CABLE));
        assertTrue(UpgradeType.DIMENSION.fits(UpgradeType.Kind.WIRELESS));
        assertFalse(UpgradeType.DIMENSION.fits(UpgradeType.Kind.CHANNEL_CABLE));
    }
}
