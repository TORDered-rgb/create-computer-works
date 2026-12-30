package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class EditorFeatureTest {
    @Test
    void nmosPassesZeroAndBlocksOne() {
        ChipLayout layout = passFet(MosfetType.NMOS);
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        simulator.setDrive(8, 0, LogicState.ONE);
        simulator.setDrive(0, 8, LogicState.ONE);
        simulator.settle();
        assertEquals(LogicState.Z, simulator.pinState("OUT"));
        assertEquals(BlueprintMessages.NMOS_BLOCKS_ONE, simulator.noteAt(31, 8));

        simulator.setDrive(0, 8, LogicState.ZERO);
        simulator.settle();
        assertEquals(LogicState.ZERO, simulator.pinState("OUT"));
    }

    @Test
    void pmosPassesOneAndBlocksZero() {
        ChipLayout layout = passFet(MosfetType.PMOS);
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        simulator.setDrive(8, 0, LogicState.ZERO);
        simulator.setDrive(0, 8, LogicState.ZERO);
        simulator.settle();
        assertEquals(LogicState.Z, simulator.pinState("OUT"));
        assertEquals(BlueprintMessages.PMOS_BLOCKS_ZERO, simulator.noteAt(31, 8));

        simulator.setDrive(0, 8, LogicState.ONE);
        simulator.settle();
        assertEquals(LogicState.ONE, simulator.pinState("OUT"));
    }

    @Test
    void transmissionGatePassesBothLevels() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.stamp(layout, 8, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 8, 12, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout.setGate(8, 0, true);
        for (int y = 1; y <= 7; y++) {
            layout.setGate(8, y, true);
        }
        layout = ChipEditor.placePin(layout, 8, 0, "EN").layout();
        layout.setGate(8, 11, true);
        for (int y = 13; y <= 31; y++) {
            layout.setGate(8, y, true);
        }
        layout = ChipEditor.placePin(layout, 8, 31, "ENb").layout();

        layout.setContactDiff(7, 8, true);
        layout.setContactDiff(7, 12, true);
        layout = BlueprintTestKit.wire(layout, 7, 8, 7, 12);
        layout = BlueprintTestKit.wire(layout, 0, 8, 7, 8);
        layout = ChipEditor.placePin(layout, 0, 8, "IN").layout();

        layout.setContactDiff(9, 8, true);
        layout.setContactDiff(9, 12, true);
        layout = BlueprintTestKit.wire(layout, 9, 8, 9, 12);
        layout = BlueprintTestKit.wire(layout, 9, 8, 31, 8);
        layout = ChipEditor.placePin(layout, 31, 8, "OUT").layout();

        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        simulator.setDrive(8, 0, LogicState.ONE);
        simulator.setDrive(8, 31, LogicState.ZERO);
        simulator.setDrive(0, 8, LogicState.ZERO);
        simulator.settle();
        assertEquals(LogicState.ZERO, simulator.pinState("OUT"));
        simulator.setDrive(0, 8, LogicState.ONE);
        simulator.settle();
        assertEquals(LogicState.ONE, simulator.pinState("OUT"));

        simulator.setDrive(8, 0, LogicState.ZERO);
        simulator.setDrive(8, 31, LogicState.ONE);
        simulator.settle();
        assertEquals(LogicState.Z, simulator.pinState("OUT"));
    }

    @Test
    void eraserPeelsVisibleLayersAndLeavesHiddenOnes() {
        ChipLayout layout = ChipLayout.empty();
        layout.setDiffusion(4, 4, Diffusion.N);
        layout.setGate(4, 4, true);
        layout.setPoly(4, 3, true);
        layout.setMetal(0, 4, 4, true);
        layout.setVia(0, 4, 4, true);
        layout.setMetalLayers(2);
        layout.setMetal(1, 4, 4, true);
        layout.setVia(1, 4, 4, true);

        LayerVisibility hideMetal2 = new LayerVisibility(true, true, true, true, new boolean[] {true, false});
        layout = ChipEditor.eraseTop(layout, 4, 4, hideMetal2).layout();
        assertTrue(layout.metal(1, 4, 4));
        assertFalse(layout.via(0, 4, 4));
        assertTrue(layout.metal(0, 4, 4));

        layout = ChipEditor.eraseTop(layout, 4, 4, LayerVisibility.allVisible(2)).layout();
        assertFalse(layout.via(1, 4, 4));
        assertTrue(layout.metal(1, 4, 4));

        layout = ChipEditor.eraseTop(layout, 4, 4, LayerVisibility.allVisible(2)).layout();
        assertFalse(layout.metal(1, 4, 4));
        assertTrue(layout.metal(0, 4, 4));

        layout = ChipEditor.eraseTop(layout, 4, 4, LayerVisibility.allVisible(2)).layout();
        assertFalse(layout.metal(0, 4, 4));
        assertTrue(layout.gate(4, 4));
        layout = ChipEditor.eraseTop(layout, 4, 4, LayerVisibility.allVisible(2)).layout();
        assertFalse(layout.gate(4, 4));
        assertEquals(Diffusion.N, layout.diffusion(4, 4));
    }

    @Test
    void secondMetalLayerStaysSeparateUntilAViaJoinsIt() {
        ChipLayout layout = ChipLayout.empty();
        layout.setMetalLayers(2);
        layout = ChipEditor.traceConductor(layout, 0, 2, 4, 6, 4).layout();
        layout = ChipEditor.traceConductor(layout, 1, 2, 6, 6, 6).layout();
        ChipNetlist open = ChipNetlistAnalyzer.analyze(layout);
        assertNotEquals(open.netAtMetal(0, 4, 4), open.netAtMetal(1, 4, 6));

        layout = ChipEditor.placeVia(layout, 1, 4, 4).layout();
        layout = ChipEditor.traceConductor(layout, 1, 4, 4, 4, 6).layout();
        ChipNetlist joined = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(joined.netAtMetal(0, 4, 4), joined.netAtMetal(1, 4, 6));
    }

    @Test
    void polyCannotBeDrawnAcrossDiffusion() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        EditResult blocked = ChipEditor.placePoly(layout, 8, 8);
        assertEquals(BlueprintMessages.POLY_ON_DIFFUSION, blocked.messageKey());
        assertFalse(blocked.layout().poly(8, 8));

        ChipLayout routed = ChipEditor.tracePoly(layout, 8, 7, 8, 5).layout();
        assertTrue(routed.poly(8, 6));
        assertTrue(routed.polyLinked(8, 7, 8, 6));
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(routed);
        assertEquals(netlist.netAt(ConductorLayer.GATE, 8, 7), netlist.netAt(ConductorLayer.POLY, 8, 5));
    }

    @Test
    void clipboardRotateAndPasteKeepsAnInternalBridge() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.wire(layout, 2, 2, 4, 2);
        ChipClipboard clip = ChipClipboard.copy(layout, 2, 2, 4, 2).rotateClockwise();
        assertEquals(1, clip.width());
        assertEquals(3, clip.height());
        EditResult pasted = clip.paste(ChipLayout.empty(), 10, 10);
        assertTrue(pasted.applied());
        assertTrue(pasted.layout().metalLinked(10, 10, 10, 11));
        assertTrue(pasted.layout().metalLinked(10, 11, 10, 12));
    }

    @Test
    void templateLibraryRoundTrips() {
        ChipLayout layout = BlueprintTestKit.wire(ChipLayout.empty(), 1, 1, 3, 1);
        ChipTemplate template = new ChipTemplate("t1", "провод", "два контакта", 3, 1, layout, TruthTable.empty());
        List<ChipTemplate> restored = TemplateCodec.read(TemplateCodec.write(List.of(template)));
        assertEquals(1, restored.size());
        assertEquals("провод", restored.getFirst().name());
        assertEquals(layout, restored.getFirst().layout());
    }

    @Test
    void autotestFailsOnXAndHonorsStayRows() {
        ChipLayout shorted = ChipLayout.empty();
        shorted = BlueprintTestKit.wire(shorted, 0, 4, 31, 4);
        shorted.setPin(new Pin(0, 4, 1, "A", PinType.INPUT));
        shorted.setPin(new Pin(31, 4, 2, "Y", PinType.OUTPUT));
        shorted.setPin(new Pin(0, 5, 3, "B", PinType.CONSTANT_1));
        shorted = BlueprintTestKit.wire(shorted, 0, 5, 0, 4);
        TruthTable conflict = new TruthTable(
                List.of("A"),
                List.of("Y"),
                List.<TruthSymbol[]>of(new TruthSymbol[] {TruthSymbol.ZERO}),
                List.<TruthSymbol[]>of(new TruthSymbol[] {TruthSymbol.ZERO})
        );
        assertFalse(ChipAutotest.run(shorted, conflict).passed());

        ChipLayout latch = srLatch();
        assertEquals(LogicState.ONE, settled(latch, LogicState.ONE, LogicState.ZERO));
        TruthTable table = new TruthTable(
                List.of("S", "R"),
                List.of("Q"),
                List.of(
                        new TruthSymbol[] {TruthSymbol.ONE, TruthSymbol.ZERO},
                        new TruthSymbol[] {TruthSymbol.ZERO, TruthSymbol.ZERO},
                        new TruthSymbol[] {TruthSymbol.ZERO, TruthSymbol.ONE},
                        new TruthSymbol[] {TruthSymbol.ZERO, TruthSymbol.ZERO}
                ),
                List.of(
                        new TruthSymbol[] {TruthSymbol.ONE},
                        new TruthSymbol[] {TruthSymbol.STAY},
                        new TruthSymbol[] {TruthSymbol.ZERO},
                        new TruthSymbol[] {TruthSymbol.STAY}
                )
        );
        ChipAutotest.AutotestResult result = ChipAutotest.run(latch, table);
        assertTrue(result.passed(), result.rows().toString());
    }

    private static ChipLayout passFet(MosfetType type) {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, type, Rotation.HORIZONTAL);
        for (int y = 0; y <= 7; y++) {
            layout.setGate(8, y, true);
        }
        layout = ChipEditor.placePin(layout, 8, 0, "G").layout();
        layout.setContactDiff(7, 8, true);
        layout = BlueprintTestKit.wire(layout, 0, 8, 7, 8);
        layout = ChipEditor.placePin(layout, 0, 8, "IN").layout();
        layout.setContactDiff(9, 8, true);
        layout = BlueprintTestKit.wire(layout, 9, 8, 31, 8);
        layout = ChipEditor.placePin(layout, 31, 8, "OUT").layout();
        return layout;
    }

    private static LogicState settled(ChipLayout layout, LogicState s, LogicState r) {
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        simulator.setDrive(18, 0, s);
        simulator.setDrive(6, 0, r);
        simulator.settle();
        return simulator.pinState("Q");
    }

    /**
     * Cross-coupled NOR SR latch. The left NOR is driven by R and QB and produces Q.
     * The right NOR is driven by S and Q and produces QB. 00 holds the previous Q.
     */
    private static ChipLayout srLatch() {
        ChipLayout layout = ChipLayout.empty();
        layout = nor(layout, 6);
        layout = nor(layout, 18);
        layout = ChipEditor.placePin(layout, 6, 0, "R").layout();
        layout = ChipEditor.placePin(layout, 18, 0, "S").layout();
        layout.setPin(layout.pin(6, 0).withType(PinType.INPUT));
        layout.setPin(layout.pin(18, 0).withType(PinType.INPUT));

        layout = ChipEditor.placePin(layout, 2, 0, "VDD").layout();
        layout.setPin(layout.pin(2, 0).withType(PinType.CONSTANT_1));
        layout = ChipEditor.placePin(layout, 0, 28, "GND").layout();
        layout.setPin(layout.pin(0, 28).withType(PinType.CONSTANT_0));
        layout = BlueprintTestKit.wire(layout, 2, 0, 2, 4);
        layout = BlueprintTestKit.wire(layout, 2, 4, 17, 4);
        layout = BlueprintTestKit.wire(layout, 0, 28, 24, 28);

        // Q crosses above the VDD rail on x=20, then leaves on the top border. QB leaves on the bottom.
        layout = BlueprintTestKit.wire(layout, 11, 6, 13, 6);
        layout = BlueprintTestKit.wire(layout, 13, 6, 13, 9);
        layout = BlueprintTestKit.wire(layout, 13, 9, 18, 9);
        layout = BlueprintTestKit.wire(layout, 18, 9, 18, 2);
        layout = BlueprintTestKit.wire(layout, 18, 2, 29, 2);
        layout = BlueprintTestKit.wire(layout, 29, 2, 29, 0);
        layout = ChipEditor.placePin(layout, 29, 0, "Q").layout();
        layout.setPin(layout.pin(29, 0).withType(PinType.OUTPUT));
        layout = BlueprintTestKit.wire(layout, 23, 6, 27, 6);
        layout = BlueprintTestKit.wire(layout, 27, 6, 27, 31);
        layout = BlueprintTestKit.wire(layout, 27, 31, 31, 31);
        layout = ChipEditor.placePin(layout, 31, 31, "QB").layout();
        layout.setPin(layout.pin(31, 31).withType(PinType.OUTPUT));

        // Q feeds the right NOR from the right, below the gate arms.
        layout.setVia(0, 29, 2, true);
        layout.setPoly(29, 2, true);
        layout = ChipEditor.tracePoly(layout, 29, 2, 30, 2).layout();
        layout = ChipEditor.tracePoly(layout, 30, 2, 30, 17).layout();
        layout = ChipEditor.tracePoly(layout, 30, 17, 23, 17).layout();
        layout = ChipEditor.tracePoly(layout, 23, 17, 23, 15).layout();
        layout = ChipEditor.tracePoly(layout, 23, 15, 22, 15).layout();

        // QB feeds the left NOR, routed below the GND rail and left of the R gate.
        layout.setVia(0, 27, 20, true);
        layout.setPoly(27, 20, true);
        layout = ChipEditor.tracePoly(layout, 27, 20, 27, 30).layout();
        layout = ChipEditor.tracePoly(layout, 27, 30, 2, 30).layout();
        layout = ChipEditor.tracePoly(layout, 2, 30, 2, 16).layout();
        layout = ChipEditor.tracePoly(layout, 2, 16, 10, 16).layout();
        layout = ChipEditor.tracePoly(layout, 10, 16, 10, 15).layout();
        return layout;
    }

    /** One NOR: series PMOS at y=6, parallel NMOS at y=14. The first gate reaches the top border. */
    private static ChipLayout nor(ChipLayout layout, int x) {
        layout = BlueprintTestKit.stamp(layout, x, 6, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, x + 4, 6, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, x, 14, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, x + 4, 14, MosfetType.NMOS, Rotation.HORIZONTAL);
        for (int y = 0; y <= 5; y++) {
            layout.setGate(x, y, true);
        }
        for (int y = 7; y <= 13; y++) {
            layout.setGate(x, y, true);
            layout.setGate(x + 4, y, true);
        }
        layout.setContactDiff(x - 1, 6, true);
        layout = BlueprintTestKit.wire(layout, x - 1, 6, x - 1, 4);
        layout.setContactDiff(x + 1, 6, true);
        layout.setContactDiff(x + 3, 6, true);
        layout = BlueprintTestKit.wire(layout, x + 1, 6, x + 1, 8);
        layout = BlueprintTestKit.wire(layout, x + 1, 8, x + 3, 8);
        layout = BlueprintTestKit.wire(layout, x + 3, 8, x + 3, 6);
        layout.setContactDiff(x + 5, 6, true);

        layout.setContactDiff(x - 1, 14, true);
        layout.setContactDiff(x + 5, 14, true);
        layout = BlueprintTestKit.wire(layout, x - 1, 14, x - 1, 28);
        layout = BlueprintTestKit.wire(layout, x + 5, 14, x + 5, 28);
        layout.setContactDiff(x + 1, 14, true);
        layout.setContactDiff(x + 3, 14, true);
        layout = BlueprintTestKit.wire(layout, x + 1, 14, x + 3, 14);
        layout = BlueprintTestKit.wire(layout, x + 5, 6, x + 5, 10);
        layout = BlueprintTestKit.wire(layout, x + 5, 10, x + 3, 10);
        layout = BlueprintTestKit.wire(layout, x + 3, 10, x + 3, 14);
        return layout;
    }
}
