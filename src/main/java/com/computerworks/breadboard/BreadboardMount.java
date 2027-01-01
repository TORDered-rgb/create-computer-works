package com.computerworks.breadboard;

/**
 * Pixel placement of the small breadboard on a block face.
 * The board is 6 px long and 2 px wide, snapped to the pixel grid and kept fully on the face.
 */
public final class BreadboardMount {
    public static final int LENGTH = 6;
    public static final int WIDTH = 2;

    private BreadboardMount() {
    }

    public record Offset(int u, int v) {
    }

    /**
     * {@code hitU} and {@code hitV} are pixel coordinates on the face, 0..16.
     * The board is centered on the snapped hit when possible, then clamped to the face.
     * {@code alongU} is true when the 6 px length runs along U.
     */
    public static Offset snap(double hitU, double hitV, boolean alongU) {
        int sizeU = alongU ? LENGTH : WIDTH;
        int sizeV = alongU ? WIDTH : LENGTH;
        int u = clamp((int) Math.floor(hitU) - sizeU / 2, 0, 16 - sizeU);
        int v = clamp((int) Math.floor(hitV) - sizeV / 2, 0, 16 - sizeV);
        return new Offset(u, v);
    }

    public static boolean fits(int u, int v, boolean alongU) {
        int sizeU = alongU ? LENGTH : WIDTH;
        int sizeV = alongU ? WIDTH : LENGTH;
        return u >= 0 && v >= 0 && u + sizeU <= 16 && v + sizeV <= 16;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
