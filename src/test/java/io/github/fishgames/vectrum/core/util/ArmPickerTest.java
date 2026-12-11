package io.github.fishgames.vectrum.core.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArmPickerTest {
    private static final int EAST = 5;
    private static final int UP = 1;
    private static final int WEST = 4;

    @Test
    void theTopOfAnEastArmMeansTheEastArm() {
        // clicked face: up (axis y, +), cable 10 px thick (half 0.3125), hit on the arm 0.4 east of the centre
        assertEquals(EAST, ArmPicker.armSide(0.4, 0.3125, 0.05, 1, 1));
    }

    @Test
    void theSideOfAWestArmMeansTheWestArm() {
        // clicked face: north (axis z, -), hit 0.45 west of the centre
        assertEquals(WEST, ArmPicker.armSide(-0.45, 0.1, -0.1875, 2, -1));
    }

    @Test
    void theEndOfAnArmMeansThatArm() {
        assertEquals(EAST, ArmPicker.armSide(0.5, 0.05, -0.05, 0, 1));
    }

    @Test
    void theCoreIsNoArm() {
        // hit on the up face of the core: the other axes stay within the half thickness
        assertEquals(-1, ArmPicker.armSide(0.1, 0.3125, -0.2, 1, 1));
        assertEquals(-1, ArmPicker.armSide(0.3125, 0.2, 0.2, 0, 1));
    }

    @Test
    void anArmThatPointsUpIsFoundFromItsSide() {
        assertEquals(UP, ArmPicker.armSide(0.1875, 0.4, 0.0, 0, 1));
    }
}
