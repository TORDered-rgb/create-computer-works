package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GateSharingTest {
    @Test
    void adjacentGateStripsShareOneNet() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 16, 1, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 16, 4, MosfetType.NMOS, Rotation.HORIZONTAL);

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        Transistor pmos = BlueprintTestKit.transistor(netlist, 16, 1);
        Transistor nmos = BlueprintTestKit.transistor(netlist, 16, 4);
        assertEquals(pmos.gateNet(), nmos.gateNet());
        assertNotEquals(pmos.terminalA(), nmos.terminalA());
        assertNotEquals(pmos.terminalB(), nmos.terminalB());
    }

    @Test
    void gateArmsCanOccupyTheSameCell() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 5, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 8, 7, MosfetType.NMOS, Rotation.HORIZONTAL);
        assertTrue(layout.gate(8, 6));
        assertEquals(Diffusion.P, layout.diffusion(8, 5));
        assertEquals(Diffusion.N, layout.diffusion(8, 7));

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(
                BlueprintTestKit.transistor(netlist, 8, 5).gateNet(),
                BlueprintTestKit.transistor(netlist, 8, 7).gateNet()
        );
    }

    @Test
    void drawnPolyMergesSeparatedGates() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 6, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 12, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        ChipNetlist before = ChipNetlistAnalyzer.analyze(layout);
        assertNotEquals(
                BlueprintTestKit.transistor(before, 6, 8).gateNet(),
                BlueprintTestKit.transistor(before, 12, 8).gateNet()
        );

        layout = ChipEditor.tracePoly(layout, 6, 7, 12, 7).layout();
        ChipNetlist after = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(
                BlueprintTestKit.transistor(after, 6, 8).gateNet(),
                BlueprintTestKit.transistor(after, 12, 8).gateNet()
        );
        assertEquals(2, after.nmosCount());
    }

    @Test
    void cmosInverterSharesInputAndSplitsThePowerRails() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.stamp(layout, 16, 1, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 16, 4, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = ChipEditor.placePin(layout, 16, 0, "IN").layout();

        layout = BlueprintTestKit.wire(layout, 15, 0, 15, 1);
        layout.setContactDiff(15, 1, true);
        layout = ChipEditor.placePin(layout, 15, 0, "VDD").layout();

        layout = BlueprintTestKit.wire(layout, 0, 4, 15, 4);
        layout.setContactDiff(15, 4, true);
        layout = ChipEditor.placePin(layout, 0, 4, "GND").layout();

        layout.setContactDiff(17, 1, true);
        layout.setContactDiff(17, 4, true);
        layout = BlueprintTestKit.wire(layout, 17, 1, 17, 4);
        layout = BlueprintTestKit.wire(layout, 17, 2, 31, 2);
        layout = ChipEditor.placePin(layout, 31, 2, "OUT").layout();

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(1, netlist.nmosCount());
        assertEquals(1, netlist.pmosCount());
        assertEquals(4, netlist.pinCount());

        Transistor pmos = BlueprintTestKit.transistor(netlist, 16, 1);
        Transistor nmos = BlueprintTestKit.transistor(netlist, 16, 4);
        int input = BlueprintTestKit.pinNet(netlist, "IN");
        int vdd = BlueprintTestKit.pinNet(netlist, "VDD");
        int gnd = BlueprintTestKit.pinNet(netlist, "GND");
        int out = BlueprintTestKit.pinNet(netlist, "OUT");

        assertEquals(input, pmos.gateNet());
        assertEquals(input, nmos.gateNet());
        assertEquals(vdd, pmos.terminalA());
        assertEquals(out, pmos.terminalB());
        assertEquals(gnd, nmos.terminalA());
        assertEquals(out, nmos.terminalB());
        assertNotEquals(input, vdd);
        assertNotEquals(input, gnd);
        assertNotEquals(input, out);
        assertNotEquals(vdd, gnd);
        assertNotEquals(vdd, out);
        assertNotEquals(gnd, out);
        assertFalse(netlist.hasWarning(DrcCode.FLOATING_GATE));
        assertFalse(netlist.hasWarning(DrcCode.SHORTED_CHANNEL));
        assertFalse(netlist.hasWarning(DrcCode.PIN_DISCONNECTED));
    }
}
