package com.computerworks.blueprint;

import java.util.List;

/**
 * Symmetric 3-terminal stamp. The channel sits on the center cell, diffusion extends one cell
 * to either side, and a 3-cell polysilicon strip crosses it.
 *
 * <pre>
 * Horizontal:          Vertical:
 *     . G .                . D .
 *     D X D                G X G
 *     . G .                . D .
 * </pre>
 */
public final class MosfetGeometry {
    private MosfetGeometry() {
    }

    public static List<Point> diffusionCells(int cx, int cy, Rotation rotation) {
        if (rotation == Rotation.HORIZONTAL) {
            return List.of(new Point(cx - 1, cy), new Point(cx, cy), new Point(cx + 1, cy));
        }
        return List.of(new Point(cx, cy - 1), new Point(cx, cy), new Point(cx, cy + 1));
    }

    public static List<Point> gateCells(int cx, int cy, Rotation rotation) {
        if (rotation == Rotation.HORIZONTAL) {
            return List.of(new Point(cx, cy - 1), new Point(cx, cy), new Point(cx, cy + 1));
        }
        return List.of(new Point(cx - 1, cy), new Point(cx, cy), new Point(cx + 1, cy));
    }
}
