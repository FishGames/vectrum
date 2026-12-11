package io.github.fishgames.vectrum.core.util;

/**
 * Finds the arm of a cable that a click hit. A click lands on a face of the cable's box: on a face of the core (then
 * the coordinate along the clicked axis is the half thickness of the cable), on the side of an arm (the coordinate
 * along an other axis reaches past that half thickness) or on the end of an arm at the block edge.
 */
public final class ArmPicker {
    /** Distance of the block edge from the centre of the block. */
    private static final double EDGE = 0.5;
    /** Tolerance for the end of an arm at the block edge and for the face of the core. */
    private static final double EPSILON = 0.02;

    private ArmPicker() {
    }

    /**
     * @param x           hit position relative to the centre of the block, -0.5 to 0.5
     * @param y           same
     * @param z           same
     * @param clickedAxis axis of the clicked face: 0 x, 1 y, 2 z
     * @param clickedSign +1 or -1: direction of the clicked face along its axis
     * @return side of the arm as the data value of a direction (0 down, 1 up, 2 north, 3 south, 4 west, 5 east), or
     * -1 when the click hit the core
     */
    public static int armSide(double x, double y, double z, int clickedAxis, int clickedSign) {
        double[] offset = {x, y, z};
        double along = Math.abs(offset[clickedAxis]);
        if (along > EDGE - EPSILON) {
            // The end of an arm at the edge of the block
            return side(clickedAxis, clickedSign);
        }
        // Otherwise along is the half thickness of the box that was hit; an arm reaches further on another axis
        int best = -1;
        double bestReach = along + EPSILON;
        for (int axis = 0; axis < 3; axis++) {
            if (axis != clickedAxis && Math.abs(offset[axis]) > bestReach) {
                bestReach = Math.abs(offset[axis]);
                best = side(axis, offset[axis] > 0 ? 1 : -1);
            }
        }
        return best;
    }

    private static int side(int axis, int sign) {
        return switch (axis) {
            case 0 -> sign > 0 ? 5 : 4;
            case 1 -> sign > 0 ? 1 : 0;
            default -> sign > 0 ? 3 : 2;
        };
    }
}
