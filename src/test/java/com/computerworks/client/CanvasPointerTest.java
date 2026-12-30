package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.computerworks.blueprint.Point;

class CanvasPointerTest {
    private static final int LEFT = 40;
    private static final int TOP = 30;
    private static final int CELL = 7;

    @Test
    void mapsTheFourCanvasCorners() {
        assertEquals(new Point(0, 0), CanvasPointer.cellAt(LEFT, TOP, LEFT, TOP, CELL));
        assertEquals(new Point(0, 0), CanvasPointer.cellAt(LEFT + CELL - 0.1, TOP + CELL - 0.1, LEFT, TOP, CELL));
        assertEquals(new Point(31, 0), CanvasPointer.cellAt(LEFT + 31 * CELL, TOP, LEFT, TOP, CELL));
        assertEquals(new Point(0, 31), CanvasPointer.cellAt(LEFT, TOP + 31 * CELL, LEFT, TOP, CELL));
        assertEquals(new Point(31, 31), CanvasPointer.cellAt(LEFT + 32 * CELL - 0.1, TOP + 32 * CELL - 0.1, LEFT, TOP, CELL));
        assertEquals(new Point(28, 22), CanvasPointer.cellAt(LEFT + 28 * CELL + 3, TOP + 22 * CELL + 3, LEFT, TOP, CELL));
    }

    @Test
    void rejectsPointsOutsideTheGrid() {
        assertNull(CanvasPointer.cellAt(LEFT - 0.1, TOP, LEFT, TOP, CELL));
        assertNull(CanvasPointer.cellAt(LEFT, TOP - 0.1, LEFT, TOP, CELL));
        assertNull(CanvasPointer.cellAt(LEFT + 32 * CELL, TOP, LEFT, TOP, CELL));
        assertNull(CanvasPointer.cellAt(LEFT, TOP + 32 * CELL, LEFT, TOP, CELL));
    }

    @Test
    void canvasClicksStartAStrokeOnlyWhenNoWidgetIsUnderTheCursor() {
        Point cell = new Point(4, 5);
        assertTrue(CanvasPointer.startsStroke(false, cell, 0));
        assertTrue(CanvasPointer.startsStroke(false, cell, 1));
        assertFalse(CanvasPointer.startsStroke(true, cell, 0));
        assertFalse(CanvasPointer.startsStroke(false, null, 0));
        assertFalse(CanvasPointer.startsStroke(false, cell, 2));
    }

    @Test
    void fractionalCellsHitAOneTwentyEightDie() {
        double cell = 224 / 128.0;
        assertEquals(new Point(0, 0), CanvasPointer.cellAt(LEFT, TOP, LEFT, TOP, cell, 128));
        assertEquals(new Point(127, 127), CanvasPointer.cellAt(LEFT + 224 - 0.1, TOP + 224 - 0.1, LEFT, TOP, cell, 128));
        assertEquals(new Point(64, 8), CanvasPointer.cellAt(LEFT + 64 * cell + 0.2, TOP + 8 * cell + 0.2, LEFT, TOP, cell, 128));
        assertNull(CanvasPointer.cellAt(LEFT + 224, TOP, LEFT, TOP, cell, 128));
    }
}
