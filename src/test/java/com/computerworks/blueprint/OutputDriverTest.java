package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.computerworks.breadboard.BreadboardGrid;
import com.computerworks.breadboard.BreadboardSpec;

class OutputDriverTest {
    @Test
    void highOutputIntoTenKilohmStaysNearTheRail() {
        float high = ChipSupply.outputVolts(17f, 10_000f, true, false);
        float low = ChipSupply.outputVolts(17f, 10_000f, false, true);
        assertTrue(high > 16.5f, "high " + high);
        assertEquals(0f, low, 0.05f);
        assertEquals(LogicState.ONE, ChipSupply.readInput(high, 0f, 17f));
        assertEquals(LogicState.X, ChipSupply.readInput(7.15f, 0f, 17f));
        assertEquals(LogicState.ZERO, ChipSupply.readInput(low, 0f, 17f));
    }

    @Test
    void sharedGridSpacesEveryHoleEvenly() {
        int previous = BreadboardGrid.holeX(BreadboardSpec.terminalHole(0, 0));
        for (int col = 1; col < BreadboardSpec.COLS; col++) {
            int x = BreadboardGrid.holeX(BreadboardSpec.terminalHole(col, 0));
            assertEquals(BreadboardGrid.PITCH, x - previous);
            previous = x;
        }
        assertEquals(132, BreadboardGrid.TEXTURE_WIDTH);
        assertEquals(44, BreadboardGrid.TEXTURE_HEIGHT);
        assertEquals(0, BreadboardGrid.TEXTURE_WIDTH * BreadboardMountWidth.WIDTH
                - BreadboardGrid.TEXTURE_HEIGHT * BreadboardMountWidth.LENGTH);
    }

    /** Board footprint keeps the texture aspect, so the top image is not stretched. */
    private static final class BreadboardMountWidth {
        static final int LENGTH = com.computerworks.breadboard.BreadboardMount.LENGTH;
        static final int WIDTH = com.computerworks.breadboard.BreadboardMount.WIDTH;
    }
}
