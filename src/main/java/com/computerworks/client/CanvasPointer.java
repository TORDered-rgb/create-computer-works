package com.computerworks.client;

import com.computerworks.blueprint.Point;

/**
 * Hit-testing for the drafting canvas. Kept free of Minecraft types so the
 * click math can be unit tested without launching the game.
 */
public final class CanvasPointer {
    private CanvasPointer() {
    }

    /**
     * Maps a mouse position to a canvas cell, or {@code null} when the cursor is outside the grid.
     * {@code cellSize} may be fractional so a large die can fit in the viewport.
     */
    public static Point cellAt(double mouseX, double mouseY, double canvasLeft, double canvasTop, double cellSize, int dieSize) {
        if (cellSize <= 0) {
            return null;
        }
        int x = (int) Math.floor((mouseX - canvasLeft) / cellSize);
        int y = (int) Math.floor((mouseY - canvasTop) / cellSize);
        if (x < 0 || y < 0 || x >= dieSize || y >= dieSize) {
            return null;
        }
        return new Point(x, y);
    }

    /** 32×32 grid with an integer cell size, used by the original pointer tests. */
    public static Point cellAt(double mouseX, double mouseY, int canvasLeft, int canvasTop, int cellSize) {
        return cellAt(mouseX, mouseY, canvasLeft, canvasTop, cellSize, 32);
    }

    /**
     * A canvas stroke starts only when the cursor is on the grid, the button is left or right,
     * and no widget (button or text field) is under the cursor.
     *
     * <p>The container screen itself consumes every click inside the GUI, so this decision has
     * to happen before that handler runs.
     */
    public static boolean startsStroke(boolean widgetUnderCursor, Point cell, int button) {
        return !widgetUnderCursor && cell != null && (button == 0 || button == 1);
    }
}
