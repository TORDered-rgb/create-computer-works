package com.computerworks.breadboard;

import java.util.List;

/** Visual jumper crossings. A crossing never joins the two nets. */
public final class JumperCrossing {
    private JumperCrossing() {
    }

    public static int overlapLevel(List<BreadboardJumper> existing, BreadboardJumper jumper) {
        int level = 0;
        for (BreadboardJumper other : existing) {
            if (other == jumper) {
                continue;
            }
            if (crosses(jumper, other)) {
                level++;
            }
        }
        return level;
    }

    public static boolean crosses(BreadboardJumper a, BreadboardJumper b) {
        if (sharesEndpoint(a, b)) {
            return false;
        }
        return segmentsCross(
                BreadboardSpec.col(a.from()), visualRow(a.from()),
                BreadboardSpec.col(a.to()), visualRow(a.to()),
                BreadboardSpec.col(b.from()), visualRow(b.from()),
                BreadboardSpec.col(b.to()), visualRow(b.to())
        );
    }

    private static boolean sharesEndpoint(BreadboardJumper a, BreadboardJumper b) {
        return a.from() == b.from() || a.from() == b.to() || a.to() == b.from() || a.to() == b.to();
    }

    private static int visualRow(int hole) {
        if (!BreadboardSpec.terminal(hole)) {
            return switch (BreadboardSpec.rail(hole)) {
                case BreadboardSpec.RAIL_TOP_PLUS -> 0;
                case BreadboardSpec.RAIL_TOP_MINUS -> 1;
                case BreadboardSpec.RAIL_BOTTOM_PLUS -> 12;
                default -> 13;
            };
        }
        int row = BreadboardSpec.row(hole);
        return row <= BreadboardSpec.ROW_E ? 2 + row : 3 + row;
    }

    private static boolean segmentsCross(int ax, int ay, int bx, int by, int cx, int cy, int dx, int dy) {
        int d1 = direction(cx, cy, dx, dy, ax, ay);
        int d2 = direction(cx, cy, dx, dy, bx, by);
        int d3 = direction(ax, ay, bx, by, cx, cy);
        int d4 = direction(ax, ay, bx, by, dx, dy);
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0));
    }

    private static int direction(int ax, int ay, int bx, int by, int px, int py) {
        return Integer.signum((bx - ax) * (py - ay) - (by - ay) * (px - ax));
    }
}
