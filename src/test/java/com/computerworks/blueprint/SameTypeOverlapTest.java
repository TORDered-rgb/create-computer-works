package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class SameTypeOverlapTest {
    @Test
    void overlappingSameTypeNmosFormsSeriesChain() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 10, 10, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 12, 10, MosfetType.NMOS, Rotation.HORIZONTAL);

        assertEquals(Diffusion.N, layout.diffusion(11, 10));
        assertFalse(layout.gate(11, 10));

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(2, netlist.nmosCount());
        Transistor first = BlueprintTestKit.transistor(netlist, 10, 10);
        Transistor second = BlueprintTestKit.transistor(netlist, 12, 10);
        assertEquals(first.terminalB(), second.terminalA());
        assertNotEquals(first.terminalA(), second.terminalB());
        assertNotEquals(first.gateNet(), second.gateNet());
        assertNotEquals(first.terminalA(), first.terminalB());
    }

    @Test
    void verticalSeriesChainSharesTheMiddleDiffusion() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, MosfetType.NMOS, Rotation.VERTICAL);
        layout = BlueprintTestKit.stamp(layout, 8, 10, MosfetType.NMOS, Rotation.VERTICAL);

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(2, netlist.nmosCount());
        Transistor first = BlueprintTestKit.transistor(netlist, 8, 8);
        Transistor second = BlueprintTestKit.transistor(netlist, 8, 10);
        assertEquals(ChannelAxis.VERTICAL, first.axis());
        assertEquals(first.terminalB(), second.terminalA());
        assertNotEquals(first.gateNet(), second.gateNet());
    }

    @Test
    void overlappingSameTypeNmosFormsParallelPair() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 10, 10, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 10, 11, MosfetType.NMOS, Rotation.HORIZONTAL);

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(2, netlist.nmosCount());
        Transistor upper = BlueprintTestKit.transistor(netlist, 10, 10);
        Transistor lower = BlueprintTestKit.transistor(netlist, 10, 11);
        assertEquals(upper.terminalA(), lower.terminalA());
        assertEquals(upper.terminalB(), lower.terminalB());
        assertEquals(upper.gateNet(), lower.gateNet());
        assertNotEquals(upper.terminalA(), upper.terminalB());
    }

    @Test
    void perpendicularSameTypeOverlapMergesIntoChannels() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        EditResult overlap = ChipEditor.placeMosfet(layout, 8, 8, MosfetType.NMOS, Rotation.VERTICAL);
        assertTrue(overlap.applied());
        ChipLayout merged = overlap.layout();
        assertEquals(Diffusion.N, merged.diffusion(8, 7));
        assertEquals(Diffusion.N, merged.diffusion(7, 8));
        assertTrue(merged.gate(8, 7));
        assertTrue(merged.gate(7, 8));
        assertEquals(5, ChipNetlistAnalyzer.analyze(merged).nmosCount());
    }

    @Test
    void rejectsPmosOverlappingNmosDiffusion() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        byte[] before = layout.toBytes();

        EditResult sameCell = ChipEditor.placeMosfet(layout, 8, 8, MosfetType.PMOS, Rotation.HORIZONTAL);
        assertFalse(sameCell.applied());
        assertEquals(BlueprintMessages.DIFFUSION_CONFLICT, sameCell.messageKey());
        assertTrue(Arrays.equals(before, sameCell.layout().toBytes()));

        EditResult sharedTerminal = ChipEditor.placeMosfet(layout, 10, 8, MosfetType.PMOS, Rotation.HORIZONTAL);
        assertFalse(sharedTerminal.applied());
        assertEquals(BlueprintMessages.DIFFUSION_CONFLICT, sharedTerminal.messageKey());
        assertEquals(Diffusion.N, sharedTerminal.layout().diffusion(9, 8));
        assertFalse(sharedTerminal.layout().gate(10, 7));
        assertEquals(0, ChipNetlistAnalyzer.analyze(sharedTerminal.layout()).pmosCount());

        assertThrows(IllegalArgumentException.class, () -> layout.setDiffusion(8, 8, Diffusion.P));
    }

    @Test
    void adjacentNAndPDiffusionStaySeparateNets() {
        ChipLayout layout = ChipLayout.empty();
        layout.setDiffusion(4, 4, Diffusion.N);
        layout.setDiffusion(5, 4, Diffusion.P);
        layout.setDiffusion(4, 5, Diffusion.N);

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(netlist.netAt(ConductorLayer.DIFFUSION, 4, 4), netlist.netAt(ConductorLayer.DIFFUSION, 4, 5));
        assertNotEquals(netlist.netAt(ConductorLayer.DIFFUSION, 4, 4), netlist.netAt(ConductorLayer.DIFFUSION, 5, 4));

        ChipLayout diagonal = ChipLayout.empty();
        diagonal.setDiffusion(2, 2, Diffusion.N);
        diagonal.setDiffusion(3, 3, Diffusion.N);
        ChipNetlist diagonalNets = ChipNetlistAnalyzer.analyze(diagonal);
        assertNotEquals(
                diagonalNets.netAt(ConductorLayer.DIFFUSION, 2, 2),
                diagonalNets.netAt(ConductorLayer.DIFFUSION, 3, 3)
        );
    }
}
