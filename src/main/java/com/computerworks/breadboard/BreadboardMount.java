package com.computerworks.breadboard;

/**
 * Pixel placement of the breadboard on a block face.
 * The board is 12 px long, 4 px wide, and 1 px thick, snapped to the pixel grid.
 */
public final class BreadboardMount {
    public static final int LENGTH = 12;
    public static final int WIDTH = 4;
    public static final int THICKNESS = 1;

    private BreadboardMount() {
    }

    public record Offset(int u, int v) {
    }

    public record Box(double x0, double y0, double z0, double x1, double y1, double z1) {
        public boolean overlaps(Box other) {
            return x0 < other.x1 && x1 > other.x0
                    && y0 < other.y1 && y1 > other.y0
                    && z0 < other.z1 && z1 > other.z0;
        }

        public boolean contains(double x, double y, double z) {
            return x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1;
        }

        public double distanceSq(double x, double y, double z) {
            double dx = x < x0 ? x0 - x : x > x1 ? x - x1 : 0;
            double dy = y < y0 ? y0 - y : y > y1 ? y - y1 : 0;
            double dz = z < z0 ? z0 - z : z > z1 ? z - z1 : 0;
            return dx * dx + dy * dy + dz * dz;
        }

        /** Boards in one block count as adjacent when their boxes are at most 1 px apart. */
        public boolean adjacent(Box other) {
            double gapX = gap(x0, x1, other.x0, other.x1);
            double gapY = gap(y0, y1, other.y0, other.y1);
            double gapZ = gap(z0, z1, other.z0, other.z1);
            return gapX <= 1.01 && gapY <= 1.01 && gapZ <= 1.01;
        }

        private static double gap(double a0, double a1, double b0, double b1) {
            if (a1 < b0) {
                return b0 - a1;
            }
            if (b1 < a0) {
                return a0 - b1;
            }
            return 0;
        }
    }

    /**
     * {@code hitU} and {@code hitV} are pixel coordinates on the face, 0..16.
     * {@code alongU} is true when the 12 px length runs along U.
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

    public static boolean alongU(net.minecraft.core.Direction attach, net.minecraft.core.Direction facing) {
        if (attach.getAxis() == net.minecraft.core.Direction.Axis.Y) {
            return facing.getAxis() == net.minecraft.core.Direction.Axis.X;
        }
        return facing.getAxis() != attach.getAxis();
    }

    public static Box box(net.minecraft.core.Direction attach, net.minecraft.core.Direction facing, int u, int v) {
        boolean along = alongU(attach, facing);
        int sizeU = along ? LENGTH : WIDTH;
        int sizeV = along ? WIDTH : LENGTH;
        double t = THICKNESS;
        return switch (attach) {
            case UP -> new Box(u, 0, v, u + sizeU, t, v + sizeV);
            case DOWN -> new Box(u, 16 - t, v, u + sizeU, 16, v + sizeV);
            case SOUTH -> new Box(u, v, 0, u + sizeU, v + sizeV, t);
            case NORTH -> new Box(u, v, 16 - t, u + sizeU, v + sizeV, 16);
            case EAST -> new Box(0, v, u, t, v + sizeV, u + sizeU);
            case WEST -> new Box(16 - t, v, u, 16, v + sizeV, u + sizeU);
        };
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
