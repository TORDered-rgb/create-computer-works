package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.computerworks.breadboard.BreadboardSpec;

class BreadboardHitTest {
    @Test
    void drawnHoleCentersHitTheSameHoleAndGapsMiss() {
        int pitch = BreadboardLayout.preferred().pitch();
        int size = BreadboardLayout.holeSize(pitch);
        int[] samples = {
                BreadboardSpec.terminalHole(0, BreadboardSpec.ROW_A),
                BreadboardSpec.terminalHole(12, BreadboardSpec.ROW_E),
                BreadboardSpec.terminalHole(12, BreadboardSpec.ROW_F),
                BreadboardSpec.terminalHole(62, BreadboardSpec.ROW_J),
                BreadboardSpec.railHole(BreadboardSpec.RAIL_TOP_PLUS, 0),
                BreadboardSpec.railHole(BreadboardSpec.RAIL_BOTTOM_MINUS, 62)
        };
        for (int hole : samples) {
            double x = BreadboardLayout.holeLeft(pitch, hole) + size / 2.0;
            double y = BreadboardLayout.holeTop(pitch, hole) + size / 2.0;
            assertEquals(hole, BreadboardLayout.holeAt(pitch, x, y), BreadboardSpec.holeName(hole));
        }
        int e = BreadboardSpec.terminalHole(3, BreadboardSpec.ROW_E);
        int f = BreadboardSpec.terminalHole(3, BreadboardSpec.ROW_F);
        assertTrue(BreadboardLayout.holeTop(pitch, f) > BreadboardLayout.holeTop(pitch, e) + size);
        double trenchY = (BreadboardLayout.holeTop(pitch, e) + size + BreadboardLayout.holeTop(pitch, f)) / 2.0;
        assertEquals(-1, BreadboardLayout.holeAt(pitch, BreadboardLayout.holeLeft(pitch, e) + 1, trenchY));
    }
}
