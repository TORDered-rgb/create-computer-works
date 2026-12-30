package com.computerworks.blueprint;

/**
 * 100 µm process node. Thresholds stay fractions of the measured rail, so a chip
 * compiled for the old 5 V node still reads inputs the same way.
 */
public final class ChipSupply {
    /** Nominal rail, in volts. */
    public static final float NOMINAL_VOLTS = 15.0f;
    /** Lowest rail that still runs the chip. */
    public static final float MIN_VOLTS = 9.0f;
    /** Highest rail the chip accepts. */
    public static final float MAX_VOLTS = 18.0f;
    /**
     * Rail at or below this value is reverse polarity. Small negative noise around
     * zero does not count.
     */
    public static final float REVERSE_VOLTS = -0.5f;
    /** Input at or below this fraction of the rail reads as 0. */
    public static final float LOW_FRACTION = 0.30f;
    /** Input at or above this fraction of the rail reads as 1. */
    public static final float HIGH_FRACTION = 0.70f;
    /** Output driver resistance, in ohms. */
    public static final float OUTPUT_OHMS = 47.0f;

    private ChipSupply() {
    }

    public static boolean inRange(float railVolts) {
        return railVolts >= MIN_VOLTS && railVolts <= MAX_VOLTS;
    }

    /** True only when VCC is clearly below GND. */
    public static boolean reversed(float railVolts) {
        return railVolts <= REVERSE_VOLTS;
    }

    public static LogicState readInput(float pinVolts, float gndVolts, float railVolts) {
        float span = railVolts - gndVolts;
        if (span <= 0.0f) {
            return LogicState.Z;
        }
        float fraction = (pinVolts - gndVolts) / span;
        if (fraction <= LOW_FRACTION) {
            return LogicState.ZERO;
        }
        if (fraction >= HIGH_FRACTION) {
            return LogicState.ONE;
        }
        return LogicState.X;
    }
}
