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
        assertTrue(BreadboardMount.LENGTH == 12 && BreadboardMount.WIDTH == 4 && BreadboardMount.THICKNESS == 1);
        BreadboardMount.Offset first = BreadboardMount.snap(2, 2, true);
        BreadboardMount.Offset second = BreadboardMount.snap(2, 8, true);
        assertTrue(BreadboardMount.fits(first.u(), first.v(), true));
        assertTrue(BreadboardMount.fits(second.u(), second.v(), true));
    }

    @Test
    void dipSwitchConnectsAcrossTheTrenchOnlyWhenOn() {
        PlacedPart part = new PlacedPart(PlacedPart.Kind.DIP4, BreadboardSpec.terminalHole(4, BreadboardSpec.ROW_E), 0);
        assertTrue(part.links().length == 0);
        part.toggleAt(BreadboardSpec.terminalHole(4, BreadboardSpec.ROW_E));
        assertTrue(part.links().length == 1);
        PlacedPart slide = new PlacedPart(PlacedPart.Kind.SLIDE, BreadboardSpec.terminalHole(1, 2), 0);
        int[][] links = slide.links();
        assertTrue(links.length == 1 && links[0][0] == BreadboardSpec.terminalHole(2, 2));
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
