package com.computerworks.breadboard;

/**
 * Classic horizontal 830-style breadboard geometry used by the GUI and the netlist.
 * Terminal strips are 63 columns of A–E and F–J. Four power rails run the full length.
 */
public final class BreadboardSpec {
    public static final int COLS = 63;
    public static final int TERMINAL_ROWS = 10;
    public static final int RAIL_COUNT = 4;
    public static final int RAIL_HOLES = 63;
    public static final int TERMINAL_HOLES = COLS * TERMINAL_ROWS;
    public static final int HOLE_COUNT = TERMINAL_HOLES + RAIL_COUNT * RAIL_HOLES;

    public static final int ROW_A = 0;
    public static final int ROW_E = 4;
    public static final int ROW_F = 5;
    public static final int ROW_J = 9;

    public static final int RAIL_TOP_PLUS = 0;
    public static final int RAIL_TOP_MINUS = 1;
    public static final int RAIL_BOTTOM_PLUS = 2;
    public static final int RAIL_BOTTOM_MINUS = 3;

    public static final char[] ROW_LETTERS = {'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J'};

    private BreadboardSpec() {
    }

    public static boolean validHole(int hole) {
        return hole >= 0 && hole < HOLE_COUNT;
    }

    public static boolean terminal(int hole) {
        return hole >= 0 && hole < TERMINAL_HOLES;
    }

    public static int terminalHole(int col, int row) {
        return col * TERMINAL_ROWS + row;
    }

    public static int railHole(int rail, int index) {
        return TERMINAL_HOLES + rail * RAIL_HOLES + index;
    }

    public static int col(int hole) {
        if (terminal(hole)) {
            return hole / TERMINAL_ROWS;
        }
        return (hole - TERMINAL_HOLES) % RAIL_HOLES;
    }

    public static int row(int hole) {
        return terminal(hole) ? hole % TERMINAL_ROWS : -1;
    }

    public static int rail(int hole) {
        return terminal(hole) ? -1 : (hole - TERMINAL_HOLES) / RAIL_HOLES;
    }

    /** Strip or rail id shared by every hole that the board itself connects. */
    public static int stripId(int hole) {
        if (terminal(hole)) {
            int row = row(hole);
            int bank = row <= ROW_E ? 0 : 1;
            return col(hole) * 2 + bank;
        }
        return COLS * 2 + rail(hole);
    }

    public static String holeName(int hole) {
        if (!validHole(hole)) {
            return "";
        }
        if (terminal(hole)) {
            return ROW_LETTERS[row(hole)] + Integer.toString(col(hole) + 1);
        }
        return switch (rail(hole)) {
            case RAIL_TOP_PLUS -> "+ top";
            case RAIL_TOP_MINUS -> "- top";
            case RAIL_BOTTOM_PLUS -> "+ bottom";
            default -> "- bottom";
        };
    }

    public static boolean trenchSide(int hole) {
        if (!terminal(hole)) {
            return false;
        }
        int row = row(hole);
        return row == ROW_E || row == ROW_F;
    }

    /**
     * DIP footprint. Pin 1 sits on row E of {@code anchorCol}. The package straddles the trench.
     * Returns terminal hole ids in package-pin order, or {@code null} when it does not fit.
     */
    public static int[] chipHoles(int anchorCol, int packagePins) {
        if (packagePins < 2 || (packagePins & 1) != 0) {
            return null;
        }
        int half = packagePins / 2;
        if (anchorCol < 0 || anchorCol + half > COLS) {
            return null;
        }
        int[] holes = new int[packagePins];
        for (int i = 0; i < half; i++) {
            holes[i] = terminalHole(anchorCol + i, ROW_E);
            holes[packagePins - 1 - i] = terminalHole(anchorCol + i, ROW_F);
        }
        return holes;
    }
}
