package com.computerworks.breadboard;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BreadboardMountTest {
    @Test
    void snapKeepsTheBoardOnTheFace() {
        BreadboardMount.Offset offset = BreadboardMount.snap(1.2, 14.8, true);
        assertTrue(BreadboardMount.fits(offset.u(), offset.v(), true));
        BreadboardMount.Offset wall = BreadboardMount.snap(15.5, 0.2, false);
        assertTrue(BreadboardMount.fits(wall.u(), wall.v(), false));
    }

    @Test
    void crossingJumpersAreDetectedAndSharedEndsAreNot() {
        BreadboardJumper a = new BreadboardJumper(
                BreadboardSpec.terminalHole(2, BreadboardSpec.ROW_A),
                BreadboardSpec.terminalHole(8, BreadboardSpec.ROW_J),
                0
        );
        BreadboardJumper b = new BreadboardJumper(
                BreadboardSpec.terminalHole(2, BreadboardSpec.ROW_J),
                BreadboardSpec.terminalHole(8, BreadboardSpec.ROW_A),
                1
        );
        BreadboardJumper shared = new BreadboardJumper(
                BreadboardSpec.terminalHole(2, BreadboardSpec.ROW_A),
                BreadboardSpec.terminalHole(4, 2),
                2
        );
        assertTrue(JumperCrossing.crosses(a, b));
        assertTrue(!JumperCrossing.crosses(a, shared));
    }
}
