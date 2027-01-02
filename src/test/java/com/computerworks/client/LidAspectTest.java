package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LidAspectTest {
    @Test
    void previewMatchesTheThreeDBodyTopFace() {
        assertEquals(3.2f, LidAspect.width(), 0.001f);
        assertEquals(2.2f, LidAspect.length(6), 0.001f);
        assertEquals(13.2f, LidAspect.length(28), 0.001f);
        assertEquals(2.6f, LidAspect.bodyMaxZ(6), 0.001f);

        int[] dip6 = LidAspect.preview(0, 0, 200, 160, 6);
        int dip6W = dip6[2] - dip6[0];
        int dip6H = dip6[3] - dip6[1];
        assertTrue(dip6W > dip6H, "DIP-6 lid is wider than it is long");
        assertEquals(3.2 / 2.2, dip6W / (double) dip6H, 0.08);

        int[] dip28 = LidAspect.preview(0, 0, 200, 160, 28);
        int dip28W = dip28[2] - dip28[0];
        int dip28H = dip28[3] - dip28[1];
        assertTrue(dip28H > dip28W, "DIP-28 lid is longer than it is wide");
        assertEquals(3.2 / 13.2, dip28W / (double) dip28H, 0.05);
    }
}
