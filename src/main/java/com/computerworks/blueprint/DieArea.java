package com.computerworks.blueprint;

import java.util.Locale;

/**
 * 100 µm cells. Die area is {@code (size * 0.1 mm)^2}. Areas are stored in
 * hundredths of a square millimetre so repeated cuts do not drift.
 */
public final class DieArea {
    public static final int CELL_MICRONS = 100;
    /** Fresh polished wafer, 500.00 mm². */
    public static final int WAFER_HUNDREDTHS = 50_000;

    private DieArea() {
    }

    public static boolean validDie(int size) {
        for (int allowed : ChipLayout.DIE_SIZES) {
            if (allowed == size) {
                return true;
            }
        }
        return false;
    }

    /** Hundredths of a mm². An 8×8 die is 64, which is 0.64 mm². */
    public static int hundredths(int dieSize) {
        if (!validDie(dieSize)) {
            return 0;
        }
        return dieSize * dieSize;
    }

    public static String formatMm2(int hundredths) {
        return String.format(Locale.ROOT, "%.2f", hundredths / 100.0);
    }
}
