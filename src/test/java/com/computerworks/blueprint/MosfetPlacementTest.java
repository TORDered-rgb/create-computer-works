package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MosfetPlacementTest {
    @Test
    void horizontalNmosStampsDiffusionAndAVerticalGate() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, MosfetType.NMOS, Rotation.HORIZONTAL);

        assertEquals(Diffusion.N, layout.diffusion(7, 8));
        assertEquals(Diffusion.N, layout.diffusion(8, 8));
        assertEquals(Diffusion.N, layout.diffusion(9, 8));
        assertTrue(layout.gate(8, 7));
        assertTrue(layout.gate(8, 8));
        assertTrue(layout.gate(8, 9));
        assertFalse(layout.gate(7, 8));
        assertEquals(Diffusion.NONE, layout.diffusion(8, 7));

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(1, netlist.nmosCount());
        assertEquals(0, netlist.pmosCount());
        Transistor transistor = BlueprintTestKit.transistor(netlist, 8, 8);
        assertEquals(ChannelAxis.HORIZONTAL, transistor.axis());
        assertEquals(MosfetType.NMOS, transistor.type());
        assertTrue(transistor.terminalA() >= 0);
        assertTrue(transistor.terminalB() >= 0);
        assertNotEquals(transistor.terminalA(), transistor.terminalB());
        assertNotEquals(transistor.gateNet(), transistor.terminalA());
        assertNotEquals(transistor.gateNet(), transistor.terminalB());
        assertEquals(3, netlist.netCount());
        assertTrue(netlist.hasWarningAt(DrcCode.FLOATING_GATE, 8, 8));
    }

    @Test
    void verticalPmosStampsDiffusionAndAHorizontalGate() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 6, 6, MosfetType.PMOS, Rotation.VERTICAL);

        assertEquals(Diffusion.P, layout.diffusion(6, 5));
        assertEquals(Diffusion.P, layout.diffusion(6, 6));
        assertEquals(Diffusion.P, layout.diffusion(6, 7));
        assertTrue(layout.gate(5, 6));
        assertTrue(layout.gate(6, 6));
        assertTrue(layout.gate(7, 6));
        assertFalse(layout.gate(6, 5));

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(1, netlist.pmosCount());
        Transistor transistor = BlueprintTestKit.transistor(netlist, 6, 6);
        assertEquals(ChannelAxis.VERTICAL, transistor.axis());
        assertEquals(MosfetType.PMOS, transistor.type());
        assertNotEquals(transistor.terminalA(), transistor.terminalB());
        assertEquals(3, netlist.netCount());
    }

    @Test
    void rejectsStampsThatDoNotFitAndLeavesTheCanvasAlone() {
        ChipLayout empty = ChipLayout.empty();
        EditResult edge = ChipEditor.placeMosfet(empty, 0, 5, MosfetType.NMOS, Rotation.HORIZONTAL);
        assertFalse(edge.applied());
        assertEquals(BlueprintMessages.OUT_OF_BOUNDS, edge.messageKey());
        assertEquals(empty, edge.layout());

        EditResult top = ChipEditor.placeMosfet(empty, 5, 0, MosfetType.PMOS, Rotation.VERTICAL);
        assertFalse(top.applied());
        assertEquals(BlueprintMessages.OUT_OF_BOUNDS, top.messageKey());

        ChipLayout placed = BlueprintTestKit.stamp(empty, 1, 5, MosfetType.NMOS, Rotation.HORIZONTAL);
        assertEquals(1, ChipNetlistAnalyzer.analyze(placed).nmosCount());
        ChipLayout far = BlueprintTestKit.stamp(empty, 30, 30, MosfetType.PMOS, Rotation.VERTICAL);
        assertEquals(1, ChipNetlistAnalyzer.analyze(far).pmosCount());
    }

    @Test
    void secondIdenticalStampIsANoOpAndEraseRemovesTheTransistor() {
        ChipLayout first = BlueprintTestKit.stamp(ChipLayout.empty(), 10, 10, MosfetType.NMOS, Rotation.HORIZONTAL);
        EditResult again = ChipEditor.placeMosfet(first, 10, 10, MosfetType.NMOS, Rotation.HORIZONTAL);
        assertFalse(again.applied());
        assertEquals(first, again.layout());
        assertEquals(1, ChipNetlistAnalyzer.analyze(again.layout()).nmosCount());

        ChipLayout erased = first;
        for (int pass = 0; pass < 3; pass++) {
            for (int y = 9; y <= 11; y++) {
                for (int x = 9; x <= 11; x++) {
                    erased = ChipEditor.erase(erased, x, y).layout();
                }
            }
        }
        assertEquals(0, ChipNetlistAnalyzer.analyze(erased).transistors().size());
        assertTrue(erased.isEmpty(10, 10));
    }
}
