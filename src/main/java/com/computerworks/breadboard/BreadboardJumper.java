package com.computerworks.breadboard;

/** One jumper between two holes. Jumpers are free in this build and are not items. */
public record BreadboardJumper(int from, int to, int color) {
    public static final int[] COLORS = {
            0xFFE23B3B, 0xFF2A2A2A, 0xFFE0C040, 0xFF3DDC6A, 0xFF4C8DFF, 0xFFE8E8E8
    };

    public BreadboardJumper {
        if (!BreadboardSpec.validHole(from) || !BreadboardSpec.validHole(to) || from == to) {
            throw new IllegalArgumentException("jumper holes");
        }
        if (color < 0 || color >= COLORS.length) {
            color = 0;
        }
    }

    public boolean touches(int hole) {
        return from == hole || to == hole;
    }
}
