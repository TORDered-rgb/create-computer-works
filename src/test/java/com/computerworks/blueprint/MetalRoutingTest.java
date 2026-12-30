package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import org.junit.jupiter.api.Test;

class MetalRoutingTest {
    @Test
    void adjacentParallelWiresStaySeparateUntilADragBridgesThem() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.wire(layout, 2, 4, 6, 4);
        layout = BlueprintTestKit.wire(layout, 2, 5, 6, 5);

        ChipNetlist separate = ChipNetlistAnalyzer.analyze(layout);
        int top = separate.netAt(ConductorLayer.METAL, 4, 4);
        int bottom = separate.netAt(ConductorLayer.METAL, 4, 5);
        assertTrue(top >= 0);
        assertTrue(bottom >= 0);
        assertNotEquals(top, bottom);
        assertFalse(layout.metalLinked(4, 4, 4, 5));

        layout = BlueprintTestKit.wire(layout, 4, 4, 4, 5);
        ChipNetlist bridged = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(bridged.netAt(ConductorLayer.METAL, 2, 4), bridged.netAt(ConductorLayer.METAL, 6, 5));
        assertTrue(layout.metalLinked(4, 4, 4, 5));

        layout = ChipEditor.erase(layout, 4, 4).layout();
        assertFalse(layout.metal(4, 4));
        assertFalse(layout.metalLinked(4, 5, 4, 4));
        assertFalse(layout.metalEdge(4, 5, ChipLayout.EDGE_NORTH));
        assertFalse(layout.metalEdge(3, 4, ChipLayout.EDGE_EAST));
        ChipNetlist broken = ChipNetlistAnalyzer.analyze(layout);
        assertNotEquals(broken.netAt(ConductorLayer.METAL, 2, 4), broken.netAt(ConductorLayer.METAL, 6, 5));
        assertEquals(broken.netAt(ConductorLayer.METAL, 2, 5), broken.netAt(ConductorLayer.METAL, 6, 5));
    }

    @Test
    void fastDragFillsAnOrthogonalPathAndBridgesEveryStep() {
        ChipLayout layout = ChipEditor.traceConductor(ChipLayout.empty(), 1, 1, 4, 3).layout();
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        int net = netlist.netAt(ConductorLayer.METAL, 1, 1);
        assertEquals(net, netlist.netAt(ConductorLayer.METAL, 4, 1));
        assertEquals(net, netlist.netAt(ConductorLayer.METAL, 4, 3));
        assertTrue(layout.metal(2, 1));
        assertTrue(layout.metal(3, 1));
        assertTrue(layout.metal(4, 2));
        assertTrue(layout.metalLinked(1, 1, 2, 1));
        assertTrue(layout.metalLinked(4, 1, 4, 2));
        assertFalse(layout.metal(1, 2));
    }

    @Test
    void clickingAPadDoesNotBridgeTheNeighbor() {
        ChipLayout layout = ChipEditor.placeConductor(ChipLayout.empty(), 3, 3).layout();
        layout = ChipEditor.placeConductor(layout, 4, 3).layout();
        assertFalse(layout.metalLinked(3, 3, 4, 3));
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertNotEquals(netlist.netAt(ConductorLayer.METAL, 3, 3), netlist.netAt(ConductorLayer.METAL, 4, 3));
    }

    @Test
    void legacyAdjacentMetalLoadsAsBridgedConductor() throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);
        out.writeInt(ChipLayout.MAGIC_V1);
        out.writeByte(ChipLayout.SIZE);
        for (int i = 0; i < ChipLayout.CELLS; i++) {
            out.writeByte(0);
            int x = i % ChipLayout.SIZE;
            int y = i / ChipLayout.SIZE;
            boolean metal = y == 8 && (x == 3 || x == 4);
            out.writeByte(metal ? ChipLayout.BIT_METAL : 0);
        }
        out.writeShort(0);
        out.flush();

        ChipLayout layout = ChipLayout.fromBytes(raw.toByteArray());
        assertEquals(1, layout.metalLayers());
        assertTrue(layout.metal(3, 8));
        assertTrue(layout.metalLinked(3, 8, 4, 8));
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(netlist.netAt(ConductorLayer.METAL, 3, 8), netlist.netAt(ConductorLayer.METAL, 4, 8));
        assertEquals(layout, ChipLayout.fromBytes(layout.toBytes()));
    }
}
