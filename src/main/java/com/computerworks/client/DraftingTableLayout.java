package com.computerworks.client;

/**
 * Drafting-table window math. Free of Minecraft types so the fit can be unit tested
 * at the window sizes Toko actually plays.
 */
public final class DraftingTableLayout {
    public static final int MARGIN = 4;
    public static final int IMAGE_WIDTH = 390;
    public static final int PREFERRED_CANVAS = 224;
    public static final int MIN_CANVAS = 96;
    public static final int CANVAS_X = 8;
    public static final int CANVAS_Y = 16;
    public static final int PANEL_X = 246;
    public static final int SLOT_X = 248;
    public static final int BUTTON = 16;
    public static final int PREFERRED_ROW = 18;
    public static final int MIN_ROW = 14;
    public static final int SLOT = 18;

    private DraftingTableLayout() {
    }

    public record Metrics(
            int imageWidth,
            int imageHeight,
            int canvas,
            int canvasX,
            int canvasY,
            int panelX,
            int row,
            int titleBoxY,
            int toolY,
            int pinY,
            int libraryY,
            int dipY,
            int dieY,
            int slotX,
            int slotY,
            int panelTop,
            int panelBottom,
            int hoverY,
            int statsY,
            int statusY,
            int top
    ) {
        public boolean panelContainsSlot() {
            return panelTop <= slotY && panelBottom >= slotY + SLOT;
        }
    }

    /** Minecraft GUI scale: logical pixels are the window size divided by the scale, rounded up. */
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
        int available = Math.max(1, screenHeight - MARGIN * 2);
        int canvas = PREFERRED_CANVAS;
        int row = PREFERRED_ROW;
        while (height(canvas, row) > available && (canvas > MIN_CANVAS || row > MIN_ROW)) {
            if (canvas > MIN_CANVAS && height(canvas, row) - CANVAS_Y - canvas > 8) {
                canvas -= 8;
            } else if (row > MIN_ROW) {
                row--;
            } else if (canvas > MIN_CANVAS) {
                canvas -= 4;
            } else {
                break;
            }
        }
        int imageHeight = Math.min(height(canvas, row), Math.max(available, screenHeight));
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
        return metrics(canvas, row, imageHeight, top);
    }

    static int height(int canvas, int row) {
        Metrics metrics = metrics(canvas, row, 0, 0);
        return Math.max(metrics.panelBottom() + 6, metrics.statusY() + 12);
    }

    private static Metrics metrics(int canvas, int row, int imageHeight, int top) {
        int toolY = 34;
        int pinY = toolY + 8 * row;
        int libraryY = pinY + row;
        int dipY = libraryY + row;
        int dieY = dipY + row;
        int slotY = dieY + row + 4;
        int panelTop = 14;
        int canvasBottom = CANVAS_Y + canvas;
        int panelBottom = Math.max(slotY + SLOT + 4, canvasBottom);
        int hoverY = canvasBottom + 8;
        int statsY = canvasBottom + 20;
        int statusY = canvasBottom + 31;
        if (imageHeight <= 0) {
            imageHeight = Math.max(panelBottom + 6, statusY + 12);
        }
        return new Metrics(
                IMAGE_WIDTH,
                imageHeight,
                canvas,
                CANVAS_X,
                CANVAS_Y,
                PANEL_X,
                row,
                16,
                toolY,
                pinY,
                libraryY,
                dipY,
                dieY,
                SLOT_X,
                slotY,
                panelTop,
                panelBottom,
                hoverY,
                statsY,
                statusY,
                top
        );
    }
}
