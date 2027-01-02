package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LidResizeTest {
    @Test
    void freeResizeMovesOnlyTheDraggedCorner() {
        LidResize.Box start = new LidResize.Box(100, 100, 200, 100);
        LidResize.Box se = LidResize.apply(start, LidResize.SE, 340, 260, false);
        assertEquals(100, se.x());
        assertEquals(100, se.y());
        assertEquals(240, se.width());
        assertEquals(160, se.height());

        LidResize.Box nw = LidResize.apply(start, LidResize.NW, 80, 70, false);
        assertEquals(300, nw.x() + nw.width());
        assertEquals(200, nw.y() + nw.height());
        assertEquals(220, nw.width());
        assertEquals(130, nw.height());
    }

    @Test
    void shiftKeepsTheStartingAspectRatio() {
        LidResize.Box start = new LidResize.Box(100, 100, 200, 100);
        LidResize.Box resized = LidResize.apply(start, LidResize.SE, 400, 160, true);
        assertEquals(100, resized.x());
        assertEquals(100, resized.y());
        assertEquals(2.0, resized.width() / (double) resized.height(), 0.05);
        assertTrue(resized.width() > start.width());
    }
}
