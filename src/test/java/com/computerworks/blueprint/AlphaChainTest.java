package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AlphaChainTest {
    @Test
    void supplyIsTheHundredMicronNode() {
        assertEquals(15f, ChipSupply.NOMINAL_VOLTS);
        assertTrue(ChipSupply.inRange(9f));
        assertTrue(ChipSupply.inRange(15f));
        assertTrue(ChipSupply.inRange(18f));
        assertFalse(ChipSupply.inRange(5f));
        assertFalse(ChipSupply.inRange(8.9f));
        assertFalse(ChipSupply.inRange(18.1f));
        assertFalse(ChipSupply.reversed(-0.2f));
        assertFalse(ChipSupply.reversed(0f));
        assertTrue(ChipSupply.reversed(-0.5f));
        assertTrue(ChipSupply.reversed(-15f));
        assertEquals(LogicState.ONE, ChipSupply.readInput(12f, 0f, 15f));
        assertEquals(LogicState.ZERO, ChipSupply.readInput(3f, 0f, 15f));
    }

    @Test
    void dieAreaUsesHundredMicronCells() {
        assertEquals(64, DieArea.hundredths(8));
        assertEquals(256, DieArea.hundredths(16));
        assertEquals(1024, DieArea.hundredths(32));
        assertEquals(4096, DieArea.hundredths(64));
        assertEquals(16384, DieArea.hundredths(128));
        assertEquals("0.64", DieArea.formatMm2(64));
        assertEquals("500.00", DieArea.formatMm2(DieArea.WAFER_HUNDREDTHS));
        assertEquals(0, DieArea.hundredths(7));
    }

    @Test
    void waferExposesOneDieAndKeepsTheRemainder() {
        WaferStock wafer = WaferStock.fresh();
        assertFalse(wafer.canCut());
        assertFalse(wafer.canExpose(7));
        wafer = wafer.expose(32);
        assertTrue(wafer.exposed());
        assertFalse(wafer.canExpose(8));
        WaferStock.Cut cut = wafer.cut();
        assertTrue(cut.cut());
        assertEquals(32, cut.dieSize());
        assertEquals(DieArea.WAFER_HUNDREDTHS - 1024, cut.remainder().remainingHundredths());
        assertFalse(cut.remainder().exposed());
        WaferStock small = cut.remainder().expose(8);
        assertTrue(small.canCut());
        WaferStock spent = new WaferStock(10, false, 0);
        assertFalse(spent.canExpose(8));
        assertFalse(spent.expose(8).exposed());
    }

    @Test
    void packagingNeedsExactlyOnePinPerPackagePin() {
        PackageJob job = PackageJob.start(8);
        assertFalse(job.readyForLid());
        for (int i = 0; i < 8; i++) {
            assertTrue(job.canAddPin());
            job = job.addPin();
        }
        assertEquals(8, job.pinsAttached());
        assertTrue(job.readyForLid());
        assertFalse(job.canAddPin());
        assertEquals(job, job.addPin());
    }

    @Test
    void dipClickSelectsThenSwapsOrMoves() {
        ChipLayout layout = inverter();
        DipPinMap map = DipPackage.autoAssign(layout, 8);
        int input = layout.pin(0, 2).index();
        int output = layout.pin(7, 2).index();
        int inputPin = map.packagePin(input);
        int outputPin = map.packagePin(output);
        assertEquals(1, inputPin);
        assertEquals(2, outputPin);

        DipPinEdit.Outcome selected = DipPinEdit.click(layout, map, 0, inputPin, 8);
        assertEquals(inputPin, selected.selectedPackagePin());
        assertFalse(selected.changed());

        DipPinEdit.Outcome swapped = DipPinEdit.click(layout, map, inputPin, outputPin, 8);
        assertTrue(swapped.changed());
        assertEquals(outputPin, swapped.map().packagePin(input));
        assertEquals(inputPin, swapped.map().packagePin(output));

        DipPinEdit.Outcome moved = DipPinEdit.click(layout, map, inputPin, 3, 8);
        assertTrue(moved.changed());
        assertEquals(3, moved.map().packagePin(input));
        assertEquals(outputPin, moved.map().packagePin(output));

        DipPinEdit.Outcome supply = DipPinEdit.click(layout, map, inputPin, DipPackage.vccPin(8), 8);
        assertFalse(supply.changed());
        assertEquals(inputPin, supply.selectedPackagePin());
        assertEquals(DipPackage.vccPin(8), map.packagePin(layout.pin(3, 0).index()));
    }

    @Test
    void labelRowHitsThePackagePin() {
        ChipLayout layout = inverter();
        DipPinMap map = DipPackage.autoAssign(layout, 8);
        DipDiagram.Scene scene = DipDiagram.build(layout, map, 8, 2, 30, 220, 190);
        DipDiagram.PinBox box = scene.pin(1);
        int hit = DipDiagram.pinAt(scene, box.x() - 12, box.y() + box.h() / 2.0, 2, 222);
        assertEquals(1, hit);
        int supply = DipDiagram.pinAt(scene, scene.pin(8).x() + 16, scene.pin(8).y() + 1, 2, 222);
        assertEquals(8, supply);
    }

    private static ChipLayout inverter() {
        ChipLayout layout = ChipLayout.empty(8);
        layout.setPin(new Pin(0, 2, 1, "IN", PinType.INPUT));
        layout.setPin(new Pin(7, 2, 2, "OUT", PinType.OUTPUT));
        layout.setPin(new Pin(3, 0, 3, "VCC", PinType.CONSTANT_1));
        layout.setPin(new Pin(3, 7, 4, "GND", PinType.CONSTANT_0));
        layout.setPackagePins(8);
        return layout;
    }
}
