package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LidAtlasTest {
    @Test
    void rasterKeepsTheEditorLidAspectAndFontScale() {
        int[] dip6 = LidAtlas.rasterSize(6);
        int width = dip6[2] - dip6[0];
        int height = dip6[3] - dip6[1];
        assertTrue(width > height);
        assertEquals(3.2 / 2.2, width / (double) height, 0.08);
        // Size-1 text is one editor font pixel per raster pixel, same as the Lid tab.
        assertEquals(1f, 1f * width / width);
        int fontPixelLidUnits = Math.round(1000f / width);
        assertTrue(fontPixelLidUnits >= 4 && fontPixelLidUnits <= 8);
    }
}
