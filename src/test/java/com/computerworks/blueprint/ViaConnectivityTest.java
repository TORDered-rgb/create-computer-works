package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ViaConnectivityTest {
    @Test
    void polysiliconTunnelJoinsMetalIslandsThroughVias() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.wire(layout, 1, 1, 2, 1);
        layout = BlueprintTestKit.wire(layout, 4, 2, 5, 2);
        for (int x = 2; x <= 4; x++) {
            layout.setGate(x, 1, true);
        }
        layout.setGate(4, 2, true);

        ChipNetlist open = ChipNetlistAnalyzer.analyze(layout);
        assertNotEquals(open.netAt(ConductorLayer.METAL, 1, 1), open.netAt(ConductorLayer.METAL, 5, 2));

        layout = BlueprintTestKit.via(layout, 2, 1);
        layout = BlueprintTestKit.via(layout, 4, 2);
        ChipNetlist bridged = ChipNetlistAnalyzer.analyze(layout);
        int island = bridged.netAt(ConductorLayer.METAL, 1, 1);
        assertEquals(island, bridged.netAt(ConductorLayer.GATE, 3, 1));
        assertEquals(island, bridged.netAt(ConductorLayer.METAL, 5, 2));
    }

    @Test
    void diffusionAndGateContactsJoinLayers() {
        ChipLayout layout = ChipLayout.empty();
        layout.setDiffusion(3, 3, Diffusion.N);
        layout.setDiffusion(4, 3, Diffusion.N);
        layout = BlueprintTestKit.wire(layout, 0, 3, 4, 3);
        layout.setPin(new Pin(0, 3, 1, "D"));

        ChipNetlist open = ChipNetlistAnalyzer.analyze(layout);
        assertNotEquals(open.netAt(ConductorLayer.DIFFUSION, 3, 3), open.netAt(ConductorLayer.METAL, 3, 3));

        layout.setContactDiff(4, 3, true);
        ChipNetlist closed = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(closed.netAt(ConductorLayer.DIFFUSION, 3, 3), closed.netAt(ConductorLayer.METAL, 0, 3));
        assertEquals(closed.netAt(ConductorLayer.DIFFUSION, 3, 3), BlueprintTestKit.pinNet(closed, "D"));

        ChipLayout gate = ChipLayout.empty();
        gate.setGate(1, 0, true);
        gate.setGate(1, 1, true);
        gate = BlueprintTestKit.wire(gate, 1, 1, 2, 1);
        gate.setPin(new Pin(1, 0, 1, "G"));
        ChipNetlist gateOpen = ChipNetlistAnalyzer.analyze(gate);
        assertNotEquals(gateOpen.netAt(ConductorLayer.GATE, 1, 1), gateOpen.netAt(ConductorLayer.METAL, 2, 1));
        assertEquals(gateOpen.netAt(ConductorLayer.GATE, 1, 0), BlueprintTestKit.pinNet(gateOpen, "G"));

        gate.setContactGate(1, 1, true);
        ChipNetlist gateClosed = ChipNetlistAnalyzer.analyze(gate);
        assertEquals(gateClosed.netAt(ConductorLayer.GATE, 1, 1), gateClosed.netAt(ConductorLayer.METAL, 2, 1));
        assertEquals(gateClosed.netAt(ConductorLayer.METAL, 2, 1), BlueprintTestKit.pinNet(gateClosed, "G"));
    }

    @Test
    void metalOnDiffusionDoesNotShortWithoutAContact() {
        ChipLayout layout = ChipLayout.empty();
        layout.setDiffusion(6, 6, Diffusion.P);
        layout.setMetal(6, 6, true);
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertNotEquals(netlist.netAt(ConductorLayer.DIFFUSION, 6, 6), netlist.netAt(ConductorLayer.METAL, 6, 6));
    }

    @Test
    void floatingGateClearsWhenTheGateReachesAPin() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 5, 5, MosfetType.NMOS, Rotation.HORIZONTAL);
        ChipNetlist floating = ChipNetlistAnalyzer.analyze(layout);
        assertTrue(floating.hasWarningAt(DrcCode.FLOATING_GATE, 5, 5));

        layout.setGate(5, 0, true);
        layout.setGate(5, 1, true);
        layout.setGate(5, 2, true);
        layout.setGate(5, 3, true);
        layout.setPin(new Pin(5, 0, 1, "IN"));
        ChipNetlist driven = ChipNetlistAnalyzer.analyze(layout);
        assertFalse(driven.hasWarning(DrcCode.FLOATING_GATE));
        assertEquals(BlueprintTestKit.pinNet(driven, "IN"), BlueprintTestKit.transistor(driven, 5, 5).gateNet());
    }

    @Test
    void shortedChannelIsReportedWhenTerminalsShareANet() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 5, 5, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout.setContactDiff(4, 5, true);
        layout.setContactDiff(6, 5, true);
        layout = BlueprintTestKit.wire(layout, 4, 5, 4, 4);
        layout = BlueprintTestKit.wire(layout, 4, 4, 6, 4);
        layout = BlueprintTestKit.wire(layout, 6, 4, 6, 5);

        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        Transistor transistor = BlueprintTestKit.transistor(netlist, 5, 5);
        assertEquals(transistor.terminalA(), transistor.terminalB());
        assertTrue(netlist.hasWarningAt(DrcCode.SHORTED_CHANNEL, 5, 5));
        assertNotEquals(transistor.gateNet(), transistor.terminalA());
    }
}
