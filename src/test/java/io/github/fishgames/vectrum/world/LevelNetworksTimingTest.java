package io.github.fishgames.vectrum.world;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Waiting phase of idle sources and the periodic state check. */
class LevelNetworksTimingTest {
    private static final BlockPos POS = new BlockPos(4, 5, 6);

    private static LevelNetworks networks() throws Exception {
        Method m = LevelNetworks.class.getDeclaredMethod("load", String.class, CompoundTag.class);
        m.setAccessible(true);
        return (LevelNetworks) m.invoke(null, "overworld", new CompoundTag());
    }

    /** Simulates the ticks of a source that moves nothing; returns the ticks at which it really ran. */
    private static java.util.List<Long> runs(LevelNetworks networks, int interval, long until) {
        java.util.List<Long> ran = new java.util.ArrayList<>();
        long now = 0;
        while (now < until) {
            if (networks.restTicks(POS, now) == 0) {
                ran.add(now);
                networks.nextDelay(POS, false, interval, now);
            }
            now += interval;
        }
        return ran;
    }

    @Test
    void idleSourceSkipsRunsLongerStepByStepUpToTheMaximum() throws Exception {
        LevelNetworks networks = networks();
        java.util.List<Long> ran = runs(networks, 10, 400);
        // three runs in the grace period, then waits of 15, 22, 33 and 40 ticks, each rounded up to the interval grid
        assertEquals(java.util.List.of(0L, 10L, 20L, 30L, 50L, 80L, 120L, 160L, 200L, 240L, 280L, 320L, 360L), ran);
    }

    @Test
    void theTickKeepsItsRegularIntervalWhileTheSourceRests() throws Exception {
        LevelNetworks networks = networks();
        for (int i = 0; i < 12; i++) {
            assertEquals(10, networks.nextDelay(POS, false, 10, i * 10L));
        }
    }

    @Test
    void aTransferEndsTheWaitingPhase() throws Exception {
        LevelNetworks networks = networks();
        runs(networks, 10, 300);
        networks.nextDelay(POS, true, 10, 300);
        assertEquals(0, networks.restTicks(POS, 301));
    }

    @Test
    void wakingEndsTheWaitingPhase() throws Exception {
        LevelNetworks networks = networks();
        runs(networks, 10, 300);
        assertTrue(networks.restTicks(POS, 301) > 0 || networks.restTicks(POS, 305) > 0);
        networks.wakeIdle(POS);
        assertEquals(0, networks.restTicks(POS, 305));
    }

    @Test
    void goodsArrivingNextToABlockWakeIt() throws Exception {
        LevelNetworks networks = networks();
        runs(networks, 10, 300);
        networks.wakeAround(POS.above());
        assertEquals(0, networks.restTicks(POS, 305));
    }

    @Test
    void intervalAtOrAboveTheMaximumIsNeverStretched() throws Exception {
        LevelNetworks networks = networks();
        assertEquals(java.util.List.of(0L, 40L, 80L, 120L), runs(networks, 40, 160));
    }

    @Test
    void arrivedGoodsAreHeldBackForTheirTransitTime() throws Exception {
        LevelNetworks networks = networks();
        assertEquals(0, networks.inTransit(POS, 100));
        networks.noteArrival(POS, 3, 100, 10);
        networks.noteArrival(POS, 2, 104, 10);
        assertEquals(5, networks.inTransit(POS, 105));
        assertEquals(2, networks.inTransit(POS, 110));
        assertEquals(0, networks.inTransit(POS, 114));
    }

    @Test
    void stateIsCheckedOncePerPeriod() throws Exception {
        LevelNetworks networks = networks();
        assertTrue(networks.refreshDue(POS, 1000));
        assertFalse(networks.refreshDue(POS, 1050));
        assertTrue(networks.refreshDue(POS, 1100));
        networks.noteRefreshed(POS, 1150);
        assertFalse(networks.refreshDue(POS, 1200));
    }
}
