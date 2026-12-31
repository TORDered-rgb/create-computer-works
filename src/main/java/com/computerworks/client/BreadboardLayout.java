package com.computerworks.client;

/**
 * Breadboard window math. Free of Minecraft types so the fit can be unit tested
 * at the window sizes Toko plays.
 */
public final class BreadboardLayout {
    public static final int MARGIN = 4;
    public static final int COLS = 63;
    public static final int PREFERRED_PITCH = 7;
    public static final int MIN_PITCH = 3;
    public static final int PANEL = 132;
    public static final int LABEL = 22;
    public static final int PREFERRED_WIDTH = 620;
    public static final int PREFERRED_HEIGHT = 248;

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

    public static Metrics fit(int screenWidth, int screenHeight) {
        int availableW = Math.max(1, screenWidth - MARGIN * 2);
        int availableH = Math.max(1, screenHeight - MARGIN * 2);
        int pitch = PREFERRED_PITCH;
        while (pitch > MIN_PITCH && (widthFor(pitch) > availableW || heightFor(pitch) > availableH)) {
            pitch--;
        }
        int imageWidth = Math.min(availableW, Math.max(widthFor(pitch), Math.min(PREFERRED_WIDTH, availableW)));
        int imageHeight = Math.min(availableH, Math.max(heightFor(pitch), Math.min(PREFERRED_HEIGHT, availableH)));
        if (imageWidth > screenWidth) {
            imageWidth = screenWidth;
        }
        if (imageHeight > screenHeight) {
            imageHeight = screenHeight;
        }
        int top;
        if (imageHeight + MARGIN * 2 <= screenHeight) {
            top = Math.max(MARGIN, (screenHeight - imageHeight) / 2);
            if (top + imageHeight > screenHeight - MARGIN) {
                top = Math.max(MARGIN, screenHeight - MARGIN - imageHeight);
            }
        } else {
            top = Math.min(MARGIN, Math.max(0, screenHeight - imageHeight));
        }
        int boardX = LABEL;
        int boardY = 28;
        int boardWidth = COLS * pitch;
        int boardHeight = rowCount() * pitch;
        int panelX = Math.max(boardX + boardWidth + 10, imageWidth - PANEL - 6);
        return new Metrics(imageWidth, imageHeight, pitch, boardX, boardY, boardWidth, boardHeight, panelX, top);
    }

    public static int rowCount() {
        // + rail, - rail, gap, A-E, trench, F-J, gap, + rail, - rail
        return 2 + 1 + 5 + 1 + 5 + 1 + 2;
    }

    static int widthFor(int pitch) {
        return LABEL + COLS * pitch + 12 + PANEL + 8;
    }

    static int heightFor(int pitch) {
        return 28 + rowCount() * pitch + 28;
    }
}
