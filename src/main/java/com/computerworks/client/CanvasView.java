package com.computerworks.client;

/**
 * Zoom and pan for the drafting canvas. The viewport stays {@link #VIEWPORT} pixels;
 * the die is fitted into it and can be magnified. Free of Minecraft types so the
 * mapping can be unit tested.
 */
public final class CanvasView {
    public static final int VIEWPORT = 224;
    public static final double MAX_CELL = 16.0;

    private int viewport = VIEWPORT;
    private int dieSize = 32;
    private double cellSize = VIEWPORT / 32.0;
    private double originX;
    private double originY;

    public CanvasView() {
        fit(32);
    }

    public int viewport() {
        return viewport;
    }

    public void setViewport(int viewport) {
        this.viewport = Math.max(32, viewport);
        fit(dieSize);
    }

    public int dieSize() {
        return dieSize;
    }

    public double cellSize() {
        return cellSize;
    }

    public double originX() {
        return originX;
    }

    public double originY() {
        return originY;
    }

    public double fitCellSize() {
        return viewport / (double) dieSize;
    }

    /** Fit the whole die in the viewport, anchored at the top-left. */
    public void fit(int size) {
        dieSize = size;
        cellSize = fitCellSize();
        originX = 0;
        originY = 0;
    }

    /**
     * Zoom toward a cursor position given in canvas-local pixels.
     * Zooming out stops at fit-to-view.
     */
    public void zoomAt(double localX, double localY, double scroll) {
        if (scroll == 0) {
            return;
        }
        double factor = scroll > 0 ? 1.15 : 1.0 / 1.15;
        double next = clamp(cellSize * factor, fitCellSize(), MAX_CELL);
        if (next == cellSize) {
            return;
        }
        double cellX = (localX - originX) / cellSize;
        double cellY = (localY - originY) / cellSize;
        cellSize = next;
        originX = localX - cellX * cellSize;
        originY = localY - cellY * cellSize;
        clampPan();
    }

    public void pan(double dx, double dy) {
        originX += dx;
        originY += dy;
        clampPan();
    }

    public int cellLeft(int cell) {
        return (int) Math.floor(originX + cell * cellSize);
    }

    public int cellTop(int cell) {
        return (int) Math.floor(originY + cell * cellSize);
    }

    public int visibleMin(double origin) {
        int cell = (int) Math.floor(-origin / cellSize) - 1;
        return Math.max(0, cell);
    }

    public int visibleMax(double origin) {
        int cell = (int) Math.ceil((viewport - origin) / cellSize) + 1;
        return Math.min(dieSize - 1, cell);
    }

    private void clampPan() {
        double drawn = dieSize * cellSize;
        if (drawn <= viewport + 0.01) {
            originX = 0;
            originY = 0;
            return;
        }
        originX = clamp(originX, viewport - drawn, 0);
        originY = clamp(originY, viewport - drawn, 0);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
