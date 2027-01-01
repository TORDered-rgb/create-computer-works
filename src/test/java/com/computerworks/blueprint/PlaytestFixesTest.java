package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

public class PlaytestFixesTest {
    @Test
    void voltsNeverPrintASignedZeroAndStatesUseSymbols() {
        assertEquals("0.00", ChipText.volts(-0.001f));
        assertEquals("0.00", ChipText.volts(0.0f));
        assertEquals("-1.25", ChipText.volts(-1.25f));
        assertEquals("4.77", ChipText.volts(4.77f));
        assertEquals("0", ChipText.state(LogicState.ZERO));
        assertEquals("1", ChipText.state(LogicState.ONE));
        assertEquals("Z", ChipText.state(LogicState.Z));
        assertEquals("X", ChipText.state(LogicState.X));
        assertEquals("Y", ChipText.padLabel(1, 6, "Y", false));
        assertEquals("VCC", ChipText.padLabel(6, 6, "K1", true));
        assertEquals("GND", ChipText.padLabel(3, 6, "K0", true));
    }

    @Test
    void crossingMetalIsNotATouchMistakeButAMetalEndStillIs() {
        ChipLayout crossing = ChipLayout.empty();
        crossing.setDiffusion(4, 4, Diffusion.N);
        crossing.setDiffusion(5, 4, Diffusion.N);
        crossing = BlueprintTestKit.wire(crossing, 2, 4, 7, 4);
        ChipNetlist crossed = ChipNetlistAnalyzer.analyze(crossing);
        assertFalse(crossed.hasWarningAt(DrcCode.METAL_TOUCHES, 4, 4));
        assertFalse(crossed.hasWarningAt(DrcCode.METAL_TOUCHES, 5, 4));

        ChipLayout isolated = ChipLayout.empty();
        isolated.setDiffusion(6, 6, Diffusion.P);
        isolated.setMetal(6, 6, true);
        assertTrue(ChipNetlistAnalyzer.analyze(isolated).hasWarningAt(DrcCode.METAL_TOUCHES, 6, 6));

        ChipLayout ended = ChipLayout.empty();
        ended.setDiffusion(8, 8, Diffusion.N);
        ended = BlueprintTestKit.wire(ended, 8, 8, 8, 12);
        assertTrue(ChipNetlistAnalyzer.analyze(ended).hasWarningAt(DrcCode.METAL_TOUCHES, 8, 8));
    }

    @Test
    void aViaElsewhereOnTheSameMetalNetClearsTheEndWarning() {
        ChipLayout layout = ChipLayout.empty();
        layout.setDiffusion(4, 4, Diffusion.N);
        layout.setDiffusion(5, 4, Diffusion.N);
        layout.setDiffusion(6, 4, Diffusion.N);
        layout = BlueprintTestKit.wire(layout, 4, 4, 8, 4);
        layout.setVia(0, 5, 4, true);
        ChipNetlist joined = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(joined.netAt(ConductorLayer.METAL, 4, 4), joined.netAt(ConductorLayer.DIFFUSION, 4, 4));
        assertFalse(joined.hasWarningAt(DrcCode.METAL_TOUCHES, 4, 4));
    }

    @Test
    void resizeExtendsTheWireToTheMovedPinAndReconnectsAfterACut() {
        ChipLayout layout = ChipLayout.empty(32);
        layout = BlueprintTestKit.wire(layout, 20, 10, 31, 10);
        layout.setPin(new Pin(31, 10, 1, "Y", PinType.OUTPUT));

        ChipLayout grown = layout.resized(64, false);
        assertTrue(grown.metal(0, 63, 10));
        assertTrue(grown.metalLinked(0, 62, 10, 63, 10));
        assertTrue(grown.metalLinked(0, 31, 10, 32, 10));
        assertEquals("Y", grown.pin(63, 10).name());

        ChipLayout shrunk = grown.resized(32, true);
        assertEquals("Y", shrunk.pin(31, 10).name());
        assertTrue(shrunk.metal(0, 31, 10));
        assertTrue(shrunk.metalLinked(0, 30, 10, 31, 10));
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(shrunk);
        assertTrue(netlist.pins().getFirst().netId() >= 0);
    }

    @Test
    void staleDipMapKeepsSuppliesAndDropsDuplicates() {
        ChipLayout layout = ChipLayout.empty();
        layout.setPackagePins(6);
        layout.setPin(new Pin(0, 2, 1, "GND", PinType.CONSTANT_0));
        layout.setPin(new Pin(0, 4, 2, "S", PinType.INPUT));
        layout.setPin(new Pin(0, 6, 3, "VCC", PinType.CONSTANT_1));
        layout.setPin(new Pin(31, 8, 4, "Q", PinType.OUTPUT));
        DipPinMap stale = DipPinMap.empty()
                .with(1, 2)
                .with(2, 3)
                .with(3, 4)
                .with(4, 4);
        layout.setDipPinMap(stale);

        DipPinMap repaired = DipPackage.repair(layout);
        assertEquals(6, DipPackage.resolvedSize(layout));
        assertEquals(3, repaired.packagePin(1));
        assertEquals(6, repaired.packagePin(3));
        assertNotEquals(repaired.packagePin(2), repaired.packagePin(4));
        assertFalse(DipPackage.isSupplyPin(6, repaired.packagePin(2)));
        assertFalse(DipPackage.isSupplyPin(6, repaired.packagePin(4)));
        assertTrue(DipPackage.validate(layout, repaired, 6) == null);
    }

    @Test
    void latchDropsStateWhenPowerLeavesAndStartsFresh() {
        ChipLayout layout = latch();
        CompiledChip chip = ChipCompiler.compile("latch", layout).chip();
        assertTrue(chip.sequential());
        int r = packageOf(layout, 6, 0);
        int s = packageOf(layout, 18, 0);
        int q = packageOf(layout, 29, 0);
        int qb = packageOf(layout, 31, 31);

        CompiledChip.Runtime runtime = chip.runtime();
        drive(runtime, r, s, LogicState.ONE, LogicState.ZERO);
        runtime.settle();
        LogicState held = runtime.packageState(q);
        assertTrue(held == LogicState.ZERO || held == LogicState.ONE);
        drive(runtime, r, s, LogicState.ZERO, LogicState.ZERO);
        runtime.settle();
        assertEquals(held, runtime.packageState(q));

        runtime.losePower();
        assertEquals(LogicState.Z, runtime.packageState(q));
        assertEquals(LogicState.Z, runtime.packageState(qb));

        Set<LogicState> seen = new HashSet<>();
        for (int seed = 1; seed <= 12; seed++) {
            drive(runtime, r, s, LogicState.ZERO, LogicState.ZERO);
            runtime.powerUp(seed);
            LogicState left = runtime.packageState(q);
            LogicState right = runtime.packageState(qb);
            assertTrue(left == LogicState.ZERO || left == LogicState.ONE, "Q " + left);
            assertTrue(right == LogicState.ZERO || right == LogicState.ONE, "QB " + right);
            assertNotEquals(left, right);
            seen.add(left);
        }
        assertEquals(2, seen.size());
    }

    @Test
    void draftingTableLatchPowersUpToComplementaryBits() {
        ChipLayout layout = latch();
        Set<LogicState> seen = new HashSet<>();
        for (int seed = 1; seed <= 16; seed++) {
            ChipLogicSimulator simulator = new ChipLogicSimulator();
            simulator.load(layout);
            simulator.setDrive(6, 0, LogicState.ZERO);
            simulator.setDrive(18, 0, LogicState.ZERO);
            simulator.powerUp(seed);
            LogicState q = simulator.pinState("Q");
            LogicState qb = simulator.pinState("QB");
            assertTrue(q == LogicState.ZERO || q == LogicState.ONE, "Q " + q);
            assertTrue(qb == LogicState.ZERO || qb == LogicState.ONE, "QB " + qb);
            assertNotEquals(q, qb, "seed " + seed + " Q=" + q + " QB=" + qb);
            seen.add(q);
        }
        assertEquals(2, seen.size());
    }

    @Test
    void feedbackGatesAreNotReportedAsFloating() {
        ChipNetlist latchNet = ChipNetlistAnalyzer.analyze(latch());
        for (DrcWarning warning : latchNet.warnings()) {
            assertNotEquals(DrcCode.FLOATING_GATE, warning.code(), warning.x() + "," + warning.y());
        }

        ChipLayout loose = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        loose.setContactDiff(7, 8, true);
        loose.setContactDiff(9, 8, true);
        ChipNetlist looseNet = ChipNetlistAnalyzer.analyze(loose);
        boolean floating = false;
        for (DrcWarning warning : looseNet.warnings()) {
            floating |= warning.code() == DrcCode.FLOATING_GATE;
        }
        assertTrue(floating);
    }

    @Test
    void diagramRoutesMappedPinsAndCachesTheResult() {
        for (int size : new int[] {8, 128}) {
            ChipLayout layout = ChipLayout.empty(size);
            layout.setPackagePins(6);
            layout.setPin(new Pin(0, 1, 1, "Y", PinType.OUTPUT));
            layout.setPin(new Pin(0, 2, 2, "A", PinType.INPUT));
            layout.setPin(new Pin(0, 3, 3, "GND", PinType.CONSTANT_0));
            layout.setPin(new Pin(size - 1, 2, 4, "B", PinType.INPUT));
            layout.setPin(new Pin(0, 5, 5, "VCC", PinType.CONSTANT_1));
            DipPinMap map = DipPackage.autoAssign(layout, 6);
            layout.setDipPinMap(map);
            DipDiagram.Scene first = DipDiagram.build(layout, map, 6, 0, 0, 220, 190);
            DipDiagram.Scene second = DipDiagram.build(layout, map, 6, 0, 0, 220, 190);
            assertEquals(5, first.routes().size());
            assertEquals(first.routes(), second.routes());
            assertEquals(6, first.pins().size());
            boolean unused = true;
            int dieRight = first.dieLeft() + first.dieSide();
            int dieBottom = first.dieTop() + first.dieSide();
            for (DipDiagram.Route route : first.routes()) {
                assertTrue(route.points().size() >= 2);
                if (route.packagePin() == 5) {
                    unused = false;
                }
                for (int i = 1; i < route.points().size(); i++) {
                    DipDiagram.XY a = route.points().get(i - 1);
                    DipDiagram.XY b = route.points().get(i);
                    int x0 = Math.min(a.x(), b.x());
                    int x1 = Math.max(a.x(), b.x());
                    int y0 = Math.min(a.y(), b.y());
                    int y1 = Math.max(a.y(), b.y());
                    assertFalse(x1 > first.dieLeft() && x0 < dieRight && y1 > first.dieTop() && y0 < dieBottom);
                }
                for (DipDiagram.XY point : route.points()) {
                    assertTrue(point.x() >= 0 && point.x() <= 220);
                    assertTrue(point.y() >= 0 && point.y() <= 190);
                }
            }
            assertTrue(unused);
        }

        ChipLayout wide = ChipLayout.empty(32);
        wide.setPackagePins(28);
        int index = 1;
        for (int pin = 1; pin <= 28; pin++) {
            if (DipPackage.isSupplyPin(28, pin)) {
                continue;
            }
            int y = pin;
            wide.setPin(new Pin(0, y, index++, "P" + pin, PinType.INPUT));
        }
        wide.setPin(new Pin(0, 30, index++, "GND", PinType.CONSTANT_0));
        wide.setPin(new Pin(31, 30, index, "VCC", PinType.CONSTANT_1));
        DipPinMap map = DipPackage.autoAssign(wide, 28);
        DipDiagram.Scene scene = DipDiagram.build(wide, map, 28, 0, 0, 220, 190);
        assertEquals(28, scene.pins().size());
        assertEquals(wide.pins().size(), scene.routes().size());
        int dieRight = scene.dieLeft() + scene.dieSide();
        int dieBottom = scene.dieTop() + scene.dieSide();
        for (DipDiagram.Route route : scene.routes()) {
            for (int i = 1; i < route.points().size(); i++) {
                DipDiagram.XY a = route.points().get(i - 1);
                DipDiagram.XY b = route.points().get(i);
                int x0 = Math.min(a.x(), b.x());
                int x1 = Math.max(a.x(), b.x());
                int y0 = Math.min(a.y(), b.y());
                int y1 = Math.max(a.y(), b.y());
                assertFalse(x1 > scene.dieLeft() && x0 < dieRight && y1 > scene.dieTop() && y0 < dieBottom);
            }
        }
    }

    @Test
    void renamingAPlacedPinKeepsItsIndex() {
        ChipLayout layout = ChipEditor.placePin(ChipLayout.empty(), 0, 4, "A", PinType.INPUT).layout();
        ChipLayout renamed = ChipEditor.placePin(layout, 0, 4, "SET", PinType.OUTPUT).layout();
        assertEquals("SET", renamed.pin(0, 4).name());
        assertEquals(PinType.OUTPUT, renamed.pin(0, 4).type());
        assertEquals(layout.pin(0, 4).index(), renamed.pin(0, 4).index());
    }

    private static void drive(CompiledChip.Runtime runtime, int r, int s, LogicState reset, LogicState set) {
        runtime.drivePackage(r, reset);
        runtime.drivePackage(s, set);
    }

    private static int packageOf(ChipLayout layout, int x, int y) {
        return DipPackage.resolved(layout).packagePin(layout.pin(x, y).index());
    }

    public static ChipLayout latch() {
        ChipLayout layout = ChipLayout.empty();
        layout = nor(layout, 6);
        layout = nor(layout, 18);
        layout = ChipEditor.placePin(layout, 6, 0, "R", PinType.INPUT).layout();
        layout = ChipEditor.placePin(layout, 18, 0, "S", PinType.INPUT).layout();
        layout = ChipEditor.placePin(layout, 2, 0, "VDD", PinType.CONSTANT_1).layout();
        layout = ChipEditor.placePin(layout, 0, 28, "GND", PinType.CONSTANT_0).layout();
        layout = BlueprintTestKit.wire(layout, 2, 0, 2, 4);
        layout = BlueprintTestKit.wire(layout, 2, 4, 17, 4);
        layout = BlueprintTestKit.wire(layout, 0, 28, 24, 28);
        layout = BlueprintTestKit.wire(layout, 11, 6, 13, 6);
        layout = BlueprintTestKit.wire(layout, 13, 6, 13, 9);
        layout = BlueprintTestKit.wire(layout, 13, 9, 18, 9);
        layout = BlueprintTestKit.wire(layout, 18, 9, 18, 2);
        layout = BlueprintTestKit.wire(layout, 18, 2, 29, 2);
        layout = BlueprintTestKit.wire(layout, 29, 2, 29, 0);
        layout = ChipEditor.placePin(layout, 29, 0, "Q", PinType.OUTPUT).layout();
        layout = BlueprintTestKit.wire(layout, 23, 6, 27, 6);
        layout = BlueprintTestKit.wire(layout, 27, 6, 27, 31);
        layout = BlueprintTestKit.wire(layout, 27, 31, 31, 31);
        layout = ChipEditor.placePin(layout, 31, 31, "QB", PinType.OUTPUT).layout();
        layout.setVia(0, 29, 2, true);
        layout.setPoly(29, 2, true);
        layout = ChipEditor.tracePoly(layout, 29, 2, 30, 2).layout();
        layout = ChipEditor.tracePoly(layout, 30, 2, 30, 17).layout();
        layout = ChipEditor.tracePoly(layout, 30, 17, 23, 17).layout();
        layout = ChipEditor.tracePoly(layout, 23, 17, 23, 15).layout();
        layout = ChipEditor.tracePoly(layout, 23, 15, 22, 15).layout();
        layout.setVia(0, 27, 20, true);
        layout.setPoly(27, 20, true);
        layout = ChipEditor.tracePoly(layout, 27, 20, 27, 30).layout();
        layout = ChipEditor.tracePoly(layout, 27, 30, 2, 30).layout();
        layout = ChipEditor.tracePoly(layout, 2, 30, 2, 16).layout();
        layout = ChipEditor.tracePoly(layout, 2, 16, 10, 16).layout();
        layout = ChipEditor.tracePoly(layout, 10, 16, 10, 15).layout();
        return layout;
    }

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
