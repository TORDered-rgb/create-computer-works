package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DraftingTableLayoutTest {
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
        assertEquals(540, DraftingTableLayout.scaled(1080, 2));
        assertEquals(360, DraftingTableLayout.scaled(1080, 3));
        assertEquals(270, DraftingTableLayout.scaled(1080, 4));
        assertEquals(505, DraftingTableLayout.scaled(1009, 2));
        assertEquals(337, DraftingTableLayout.scaled(1009, 3));
        assertEquals(253, DraftingTableLayout.scaled(1009, 4));
    }

    private static void assertFits(int windowWidth, int windowHeight, int scale) {
        int screenWidth = DraftingTableLayout.scaled(windowWidth, scale);
        int screenHeight = DraftingTableLayout.scaled(windowHeight, scale);
        DraftingTableLayout.Metrics metrics = DraftingTableLayout.fitWindow(windowWidth, windowHeight, scale);
        assertTrue(metrics.imageWidth() <= screenWidth, windowWidth + "x" + windowHeight + " @" + scale + " width");
        assertTrue(metrics.imageHeight() <= screenHeight, windowWidth + "x" + windowHeight + " @" + scale + " height " + metrics.imageHeight() + " > " + screenHeight);
        assertTrue(metrics.top() >= 0, "top");
        assertTrue(metrics.top() + metrics.imageHeight() <= screenHeight, "bottom cropped");
        if (metrics.imageHeight() + DraftingTableLayout.MARGIN * 2 <= screenHeight) {
            assertTrue(metrics.top() >= DraftingTableLayout.MARGIN, "top margin");
        }
        assertTrue(metrics.panelContainsSlot(), "slot outside dark panel");
        assertTrue(metrics.canvas() >= DraftingTableLayout.MIN_CANVAS);
        assertTrue(metrics.slotY() + DraftingTableLayout.SLOT <= metrics.imageHeight());
    }
}
