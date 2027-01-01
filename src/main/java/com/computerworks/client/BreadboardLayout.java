package com.computerworks.client;

import com.computerworks.breadboard.BreadboardSpec;

/**
 * Breadboard window math and hole hit-testing. Free of Minecraft types so the
 * fit and the drawn grid can be unit tested together.
 */
public final class BreadboardLayout {
    public static final int MARGIN = 4;
    public static final int COLS = 63;
    public static final int PREFERRED_PITCH = 6;
    public static final int MIN_PITCH = 3;
    public static final int PANEL = 118;
    public static final int LABEL = 16;
    public static final int INV_WIDTH = 162;
    public static final int INV_HEIGHT = 76;

    private BreadboardLayout() {
    }

    public record Metrics(
            int imageWidth,
            int imageHeight,
            int pitch,
            int boardX,
            int boardY,
            int boardWidth,
            int boardHeight,
            int panelX,
            int invLeft,
            int invTop,
            int top
    ) {
    }

    public static int scaled(int window, int scale) {
        if (scale <= 0) {
            throw new IllegalArgumentException("gui scale");
        }
        return (window + scale - 1) / scale;
    }

    public static Metrics fitWindow(int windowWidth, int windowHeight, int scale) {
        return fit(scaled(windowWidth, scale), scaled(windowHeight, scale));
    }

    public static Metrics preferred() {
        return metrics(5, 0);
    }

    public static Metrics fit(int screenWidth, int screenHeight) {
        int availableW = Math.max(1, screenWidth - MARGIN * 2);
        int availableH = Math.max(1, screenHeight - MARGIN * 2);
        int pitch = PREFERRED_PITCH;
        while (pitch > MIN_PITCH && (widthFor(pitch) > availableW || heightFor(pitch) > availableH)) {
            pitch--;
        }
        Metrics base = metrics(pitch, 0);
        int top;
        if (base.imageHeight() + MARGIN * 2 <= screenHeight) {
            top = Math.max(MARGIN, (screenHeight - base.imageHeight()) / 2);
            if (top + base.imageHeight() > screenHeight - MARGIN) {
                top = Math.max(MARGIN, screenHeight - MARGIN - base.imageHeight());
            }
        } else {
            top = Math.min(MARGIN, Math.max(0, screenHeight - base.imageHeight()));
        }
        return metrics(pitch, top);
    }

    private static Metrics metrics(int pitch, int top) {
        int imageWidth = widthFor(pitch);
        int imageHeight = heightFor(pitch);
        int boardX = LABEL;
        int boardY = 18;
        int boardWidth = COLS * pitch;
        int boardHeight = boardPixelHeight(pitch);
        int panelX = boardX + boardWidth + 8;
        int invLeft = Math.max(8, (imageWidth - INV_WIDTH) / 2);
        int invTop = boardY + boardHeight + 16;
        return new Metrics(imageWidth, imageHeight, pitch, boardX, boardY, boardWidth, boardHeight, panelX, invLeft, invTop, top);
    }

    public static int boardPixelHeight(int pitch) {
        // red, +holes, -holes, blue, groove, numbers, A-E, trench, F-J, groove, red, +holes, -holes, blue
        return 1 + pitch + pitch + 1 + 2 + 9 + 5 * pitch + Math.max(3, pitch / 2) + 5 * pitch + 2 + 1 + pitch + pitch + 1;
    }

    public static int widthFor(int pitch) {
        return LABEL + COLS * pitch + 8 + PANEL + 8;
    }

    public static int heightFor(int pitch) {
        return 18 + boardPixelHeight(pitch) + 16 + INV_HEIGHT + 8;
    }

    /** Hole rectangle left, relative to the board origin. */
    public static int holeLeft(int pitch, int hole) {
        return BreadboardSpec.col(hole) * pitch + 1;
    }

    /** Hole rectangle top, relative to the board origin. Matches the drawn grid. */
    public static int holeTop(int pitch, int hole) {
        int y = 1; // after the top red line
        if (!BreadboardSpec.terminal(hole)) {
            int rail = BreadboardSpec.rail(hole);
            return switch (rail) {
                case BreadboardSpec.RAIL_TOP_PLUS -> y;
                case BreadboardSpec.RAIL_TOP_MINUS -> y + pitch;
                case BreadboardSpec.RAIL_BOTTOM_PLUS -> bottomRailTop(pitch);
                default -> bottomRailTop(pitch) + pitch;
            };
        }
        int mainTop = mainFieldTop(pitch);
        int row = BreadboardSpec.row(hole);
        if (row <= BreadboardSpec.ROW_E) {
            return mainTop + row * pitch;
        }
        return mainTop + 5 * pitch + trenchHeight(pitch) + (row - BreadboardSpec.ROW_F) * pitch;
    }

    public static int holeSize(int pitch) {
        return Math.max(1, pitch - 2);
    }

    public static int mainFieldTop(int pitch) {
        return 1 + pitch + pitch + 1 + 2 + 9;
    }

    public static int trenchTop(int pitch) {
        return mainFieldTop(pitch) + 5 * pitch;
    }

    public static int trenchHeight(int pitch) {
        return Math.max(3, pitch / 2);
    }

    public static int bottomRailTop(int pitch) {
        return trenchTop(pitch) + trenchHeight(pitch) + 5 * pitch + 2 + 1;
    }

    /**
     * Maps a point relative to the board origin to a hole, or -1.
     * The hit box is exactly the drawn hole square.
     */
    public static int holeAt(int pitch, double localX, double localY) {
        int size = holeSize(pitch);
        for (int hole = 0; hole < BreadboardSpec.HOLE_COUNT; hole++) {
            int x = holeLeft(pitch, hole);
            int y = holeTop(pitch, hole);
            if (localX >= x && localX < x + size && localY >= y && localY < y + size) {
                return hole;
            }
        }
        return -1;
    }
}
