package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BreadboardLayoutTest {
    @Test
    void windowedMaximizedLayoutsFitGuiScalesTwoThreeAndFour() {
        assertFits(1920, 1080, 2);
        assertFits(1920, 1080, 3);
        assertFits(1920, 1080, 4);
        assertFits(1920, 1009, 2);
        assertFits(1920, 1009, 3);
        assertFits(1920, 1009, 4);
    }

    @Test
    void scaledHeightMatchesMinecraftRounding() {
        assertEquals(540, BreadboardLayout.scaled(1080, 2));
        assertEquals(360, BreadboardLayout.scaled(1080, 3));
        assertEquals(270, BreadboardLayout.scaled(1080, 4));
        assertEquals(505, BreadboardLayout.scaled(1009, 2));
        assertEquals(337, BreadboardLayout.scaled(1009, 3));
        assertEquals(253, BreadboardLayout.scaled(1009, 4));
    }

    private static void assertFits(int windowWidth, int windowHeight, int scale) {
        int screenWidth = BreadboardLayout.scaled(windowWidth, scale);
        int screenHeight = BreadboardLayout.scaled(windowHeight, scale);
        BreadboardLayout.Metrics metrics = BreadboardLayout.fitWindow(windowWidth, windowHeight, scale);
        assertTrue(metrics.imageWidth() <= screenWidth, windowWidth + "x" + windowHeight + " @" + scale + " width");
        assertTrue(metrics.imageHeight() <= screenHeight, windowWidth + "x" + windowHeight + " @" + scale + " height");
        assertTrue(metrics.top() >= 0);
        assertTrue(metrics.top() + metrics.imageHeight() <= screenHeight);
        if (metrics.imageHeight() + BreadboardLayout.MARGIN * 2 <= screenHeight) {
            assertTrue(metrics.top() >= BreadboardLayout.MARGIN);
        }
        assertTrue(metrics.boardX() + metrics.boardWidth() <= metrics.imageWidth());
        assertTrue(metrics.boardY() + metrics.boardHeight() <= metrics.imageHeight());
        assertTrue(metrics.pitch() >= BreadboardLayout.MIN_PITCH);
    }
}
