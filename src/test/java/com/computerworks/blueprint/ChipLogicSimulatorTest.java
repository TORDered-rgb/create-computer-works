package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ChipLogicSimulatorTest {
    @Test
    void cmosInverterMatchesNotTruthTable() {
        ChipLayout layout = inverter();
        ChipLogicSimulator simulator = drivenInverter(layout);

        simulator.setDrive(16, 0, LogicState.ZERO);
        simulator.settle();
        assertEquals(LogicState.ONE, simulator.pinState("OUT"));

        simulator.setDrive(16, 0, LogicState.ONE);
        simulator.settle();
        assertEquals(LogicState.ZERO, simulator.pinState("OUT"));

        simulator.setDrive(16, 0, LogicState.Z);
        simulator.settle();
        assertEquals(LogicState.Z, simulator.pinState("OUT"));
    }

    @Test
    void cmosNandMatchesAllFourRows() {
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(nand());
        simulator.setDrive(4, 0, LogicState.ONE);
        simulator.setDrive(0, 20, LogicState.ZERO);

        assertNand(simulator, LogicState.ZERO, LogicState.ZERO, LogicState.ONE);
        assertNand(simulator, LogicState.ZERO, LogicState.ONE, LogicState.ONE);
        assertNand(simulator, LogicState.ONE, LogicState.ZERO, LogicState.ONE);
        assertNand(simulator, LogicState.ONE, LogicState.ONE, LogicState.ZERO);
    }

    @Test
    void undrivenNetStaysFloatingAndOpposedDrivesConflict() {
        ChipLayout floating = ChipLayout.empty();
        floating = BlueprintTestKit.wire(floating, 0, 2, 5, 2);
        floating.setPin(new Pin(0, 2, 1, "FLOAT"));
        ChipLogicSimulator open = new ChipLogicSimulator();
        open.load(floating);
        open.settle();
        assertEquals(LogicState.Z, open.pinState("FLOAT"));
        assertEquals(LogicState.Z, open.stateAt(4, 2));

        ChipLayout shorted = ChipLayout.empty();
        shorted = BlueprintTestKit.wire(shorted, 0, 6, 31, 6);
        shorted.setPin(new Pin(0, 6, 1, "HI"));
        shorted.setPin(new Pin(31, 6, 2, "LO"));
        ChipLogicSimulator conflict = new ChipLogicSimulator();
        conflict.load(shorted);
        conflict.setDrive(0, 6, LogicState.ONE);
        conflict.setDrive(31, 6, LogicState.ZERO);
        conflict.settle();
        assertEquals(LogicState.X, conflict.stateAt(0, 6));
        assertEquals(LogicState.X, conflict.stateAt(3, 6));
        assertEquals(LogicState.X, conflict.stateAt(31, 6));
    }

    @Test
    void pinClickCyclesObserveLowHigh() {
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        ChipLayout layout = ChipLayout.empty();
        layout.setPin(new Pin(0, 1, 1, "IN"));
        simulator.load(layout);
        assertEquals(LogicState.Z, simulator.driveAt(0, 1));
        assertEquals(LogicState.ZERO, simulator.cyclePin(0, 1));
        assertEquals(LogicState.ONE, simulator.cyclePin(0, 1));
        assertEquals(LogicState.Z, simulator.cyclePin(0, 1));
    }

    private static void assertNand(ChipLogicSimulator simulator, LogicState a, LogicState b, LogicState out) {
        simulator.setDrive(6, 0, a);
        simulator.setDrive(10, 0, b);
        simulator.settle();
        assertEquals(out, simulator.pinState("OUT"), "A=" + a.symbol() + " B=" + b.symbol());
    }

    private static ChipLogicSimulator drivenInverter(ChipLayout layout) {
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        simulator.setDrive(15, 0, LogicState.ONE);
        simulator.setDrive(0, 4, LogicState.ZERO);
        return simulator;
    }

    private static ChipLayout inverter() {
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
        return layout;
    }

    /**
     * Two parallel PMOS pull the output up. Two series NMOS pull it down.
     * A is the gate column at x=6, B at x=10.
     */
    private static ChipLayout nand() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.stamp(layout, 6, 6, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 10, 6, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 6, 16, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 10, 16, MosfetType.NMOS, Rotation.HORIZONTAL);

        for (int y = 0; y <= 15; y++) {
            layout.setGate(6, y, true);
            layout.setGate(10, y, true);
        }
        layout = ChipEditor.placePin(layout, 6, 0, "A").layout();
        layout = ChipEditor.placePin(layout, 10, 0, "B").layout();

        layout.setContactDiff(5, 6, true);
        layout.setContactDiff(9, 6, true);
        layout = BlueprintTestKit.wire(layout, 4, 0, 4, 4);
        layout = BlueprintTestKit.wire(layout, 4, 4, 5, 4);
        layout = BlueprintTestKit.wire(layout, 5, 4, 5, 6);
        layout = BlueprintTestKit.wire(layout, 4, 4, 9, 4);
        layout = BlueprintTestKit.wire(layout, 9, 4, 9, 6);
        layout = ChipEditor.placePin(layout, 4, 0, "VDD").layout();

        layout.setContactDiff(11, 16, true);
        layout = BlueprintTestKit.wire(layout, 11, 16, 11, 20);
        layout = BlueprintTestKit.wire(layout, 0, 20, 11, 20);
        layout = ChipEditor.placePin(layout, 0, 20, "GND").layout();

        layout.setContactDiff(7, 16, true);
        layout.setContactDiff(9, 16, true);
        layout = BlueprintTestKit.wire(layout, 7, 16, 9, 16);

        layout.setContactDiff(7, 6, true);
        layout.setContactDiff(11, 6, true);
        layout.setContactDiff(5, 16, true);
        layout = BlueprintTestKit.wire(layout, 7, 6, 7, 8);
        layout = BlueprintTestKit.wire(layout, 7, 8, 12, 8);
        layout = BlueprintTestKit.wire(layout, 11, 6, 12, 6);
        layout = BlueprintTestKit.wire(layout, 12, 6, 12, 8);
        layout = BlueprintTestKit.wire(layout, 5, 16, 5, 12);
        layout = BlueprintTestKit.wire(layout, 5, 12, 12, 12);
        layout = BlueprintTestKit.wire(layout, 12, 8, 12, 12);
        layout = BlueprintTestKit.wire(layout, 12, 12, 31, 12);
        layout = ChipEditor.placePin(layout, 31, 12, "OUT").layout();
        return layout;
    }
}
