package io.github.fishgames.vectrum.core.routing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnergyTraitsTest {
    @Test
    void startRoleFollowsWhatTheBlockReports() {
        assertEquals(ChannelRole.PULL, new EnergyTraits(true, false, 100).startRole());
        assertEquals(ChannelRole.PUSH, new EnergyTraits(false, true, 100).startRole());
        assertEquals(ChannelRole.PUSH, new EnergyTraits(true, true, 100).startRole());
        assertEquals(ChannelRole.PULL, new EnergyTraits(false, false, 100).startRole());
    }

    @Test
    void onlyAStorageThatReportsNeitherFlagButHasCapacityNeedsARelay() {
        assertTrue(new EnergyTraits(false, false, 1).needsRelay());
        assertFalse(new EnergyTraits(false, false, 0).needsRelay());
        assertFalse(new EnergyTraits(true, false, 100).needsRelay());
        assertFalse(new EnergyTraits(false, true, 100).needsRelay());
    }
}
