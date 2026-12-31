package com.computerworks.breadboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BreadboardNetlistTest {
    @Test
    void fiveHoleStripAndRailAreConnectedAndTrenchSplitsColumns() {
        BreadboardState state = new BreadboardState();
        int a1 = BreadboardSpec.terminalHole(0, BreadboardSpec.ROW_A);
        int e1 = BreadboardSpec.terminalHole(0, BreadboardSpec.ROW_E);
        int f1 = BreadboardSpec.terminalHole(0, BreadboardSpec.ROW_F);
        int plusA = BreadboardSpec.railHole(BreadboardSpec.RAIL_TOP_PLUS, 0);
        int plusB = BreadboardSpec.railHole(BreadboardSpec.RAIL_TOP_PLUS, 40);
        assertTrue(BreadboardNetlist.connected(state, a1, e1));
        assertFalse(BreadboardNetlist.connected(state, e1, f1));
        assertTrue(BreadboardNetlist.connected(state, plusA, plusB));
        assertEquals("E1", BreadboardSpec.holeName(e1));
        assertEquals("+ top", BreadboardSpec.holeName(plusA));
    }

    @Test
    void jumperJoinsTwoStrips() {
        BreadboardState state = new BreadboardState();
        int e1 = BreadboardSpec.terminalHole(0, BreadboardSpec.ROW_E);
        int a8 = BreadboardSpec.terminalHole(7, BreadboardSpec.ROW_A);
        assertFalse(BreadboardNetlist.connected(state, e1, a8));
        assertTrue(state.addJumper(e1, a8, 0));
        assertTrue(BreadboardNetlist.connected(state, e1, a8));
        assertTrue(BreadboardNetlist.connected(state, BreadboardSpec.terminalHole(0, BreadboardSpec.ROW_A), a8));
    }

    @Test
    void dipFootprintStraddlesTheTrenchAndRejectsTheEdge() {
        int[] dip8 = BreadboardSpec.chipHoles(10, 8);
        assertNotNull(dip8);
        assertEquals(8, dip8.length);
        assertEquals(BreadboardSpec.terminalHole(10, BreadboardSpec.ROW_E), dip8[0]);
        assertEquals(BreadboardSpec.terminalHole(10, BreadboardSpec.ROW_F), dip8[7]);
        assertEquals(BreadboardSpec.terminalHole(13, BreadboardSpec.ROW_E), dip8[3]);
        assertEquals(BreadboardSpec.terminalHole(13, BreadboardSpec.ROW_F), dip8[4]);
        assertNull(BreadboardSpec.chipHoles(61, 8));
        assertNull(BreadboardSpec.chipHoles(0, 7));
    }
}
