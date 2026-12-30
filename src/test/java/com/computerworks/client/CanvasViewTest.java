package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.computerworks.blueprint.Point;

class CanvasViewTest {
    @Test
    void fitShowsTheWholeDieAndWheelZoomsTowardTheCursor() {
        CanvasView view = new CanvasView();
        view.fit(128);
        assertEquals(224 / 128.0, view.cellSize(), 1e-9);
        assertEquals(0, view.cellLeft(0));
        assertEquals(224, view.cellLeft(128));

        view.zoomAt(112, 112, 1);
        assertTrue(view.cellSize() > view.fitCellSize());
        Point cell = CanvasPointer.cellAt(40 + view.originX() + 10 * view.cellSize() + 0.2, 30 + view.originY() + 10 * view.cellSize() + 0.2,
                40 + view.originX(), 30 + view.originY(), view.cellSize(), 128);
        assertEquals(new Point(10, 10), cell);

        view.fit(128);
        view.zoomAt(10, 10, -1);
        assertEquals(view.fitCellSize(), view.cellSize(), 1e-9);
    }

    @Test
    void panStaysInsideTheZoomedDie() {
        CanvasView view = new CanvasView();
        view.fit(64);
        view.zoomAt(0, 0, 4);
        view.pan(-10_000, -10_000);
        assertTrue(view.originX() <= 0);
        assertTrue(view.originX() >= 224 - 64 * view.cellSize() - 0.01);
        view.pan(10_000, 10_000);
        assertEquals(0, view.originX(), 1e-6);
        assertEquals(0, view.originY(), 1e-6);
    }
}
