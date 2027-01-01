package com.computerworks.breadboard;

/**
 * One hole layout for the breadboard texture, the world board, and the GUI.
 * Texture pixels use {@link #PITCH}. Callers scale those pixels onto whatever
 * board size they draw.
 */
public final class BreadboardGrid {
    public static final int PITCH = 2;
    public static final int MARGIN_X = 3;
    public static final int TEXTURE_WIDTH = MARGIN_X * 2 + BreadboardSpec.COLS * PITCH;
    public static final int TEXTURE_HEIGHT = 44;

    private BreadboardGrid() {
    }

    public static int holeX(int hole) {
        return MARGIN_X + BreadboardSpec.col(hole) * PITCH + PITCH / 2;
    }

    public static int holeY(int hole) {
        if (!BreadboardSpec.terminal(hole)) {
            return switch (BreadboardSpec.rail(hole)) {
                case BreadboardSpec.RAIL_TOP_PLUS -> 3;
                case BreadboardSpec.RAIL_TOP_MINUS -> 3 + PITCH;
                case BreadboardSpec.RAIL_BOTTOM_PLUS -> TEXTURE_HEIGHT - 3 - PITCH;
                default -> TEXTURE_HEIGHT - 3;
            };
        }
        int row = BreadboardSpec.row(hole);
        int top = 10;
        if (row <= BreadboardSpec.ROW_E) {
            return top + row * PITCH;
        }
        return top + 5 * PITCH + 3 + (row - BreadboardSpec.ROW_F) * PITCH;
    }

    /** Column position in 0..1 along the long side, at the hole center. */
    public static float along(int hole) {
        return holeX(hole) / (float) TEXTURE_WIDTH;
    }

    /** Row position in 0..1 across the short side, at the hole center. */
    public static float across(int hole) {
        return holeY(hole) / (float) TEXTURE_HEIGHT;
    }
}
