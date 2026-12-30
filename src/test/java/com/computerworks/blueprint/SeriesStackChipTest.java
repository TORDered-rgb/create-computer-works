package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Playtest topology: two overlapped series PMOS from VCC to the output, two overlapped
 * series NMOS from GND to the output, shared gates A and B.
 */
class SeriesStackChipTest {
    @Test
    void compiledSeriesStackMatchesTheTableSimulator() {
        ChipLayout layout = seriesStack();
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertEquals(2, netlist.transistors().stream().filter(t -> t.type() == MosfetType.PMOS).count());
        assertEquals(2, netlist.transistors().stream().filter(t -> t.type() == MosfetType.NMOS).count());

        ChipCompiler.Result compiled = ChipCompiler.compile("stack", layout);
        assertTrue(compiled.ok(), compiled.errorKey());
        CompiledChip chip = compiled.chip();

        assertRow(layout, chip, LogicState.ZERO, LogicState.ZERO, LogicState.ONE);
        assertRow(layout, chip, LogicState.ONE, LogicState.ZERO, LogicState.Z);
        assertRow(layout, chip, LogicState.ZERO, LogicState.ONE, LogicState.Z);
        assertRow(layout, chip, LogicState.ONE, LogicState.ONE, LogicState.ZERO);
    }

    @Test
    void groundedInputsReadAsZeroAndAHighOutputClosesTheDriver() {
        assertEquals(LogicState.ZERO, ChipSupply.readInput(0f, 0f, 5f));
        assertEquals(LogicState.ZERO, ChipSupply.readInput(0.02f, 0f, 5f));
        assertEquals(LogicState.ONE, ChipSupply.readInput(5f, 0f, 5f));
        // A supply whose ground is not the solver reference must still read a grounded input as 0.
        assertEquals(LogicState.ZERO, ChipSupply.readInput(1.0f, 1.0f, 6.0f));
        assertEquals(LogicState.ONE, ChipSupply.readInput(6.0f, 1.0f, 6.0f));
    }

    private static void assertRow(ChipLayout layout, CompiledChip chip, LogicState a, LogicState b, LogicState expected) {
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        simulator.setDrive(18, 0, a);
        simulator.setDrive(20, 0, b);
        simulator.settle();
        assertEquals(expected, simulator.pinState("OUT"), "simulator " + a + b);

        CompiledChip.Runtime runtime = chip.runtime();
        DipPinMap map = DipPackage.resolved(layout);
        runtime.drivePackage(map.packagePin(layout.pin(18, 0).index()), a);
        runtime.drivePackage(map.packagePin(layout.pin(20, 0).index()), b);
        runtime.settle();
        int out = map.packagePin(layout.pin(31, 8).index());
        assertEquals(expected, runtime.packageState(out), "compiled " + a + b);
    }

    static ChipLayout seriesStack() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.stamp(layout, 18, 8, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 20, 8, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 18, 10, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 20, 10, MosfetType.NMOS, Rotation.HORIZONTAL);
        for (int y = 0; y <= 11; y++) {
            layout.setGate(18, y, true);
            layout.setGate(20, y, true);
        }
        layout = ChipEditor.placePin(layout, 18, 0, "A", PinType.INPUT).layout();
        layout = ChipEditor.placePin(layout, 20, 0, "B", PinType.INPUT).layout();

        for (int x = 1; x <= 16; x++) {
            layout.setDiffusion(x, 8, Diffusion.P);
        }
        layout.setContactDiff(16, 8, true);
        layout = BlueprintTestKit.wire(layout, 0, 8, 16, 8);
        layout = ChipEditor.placePin(layout, 0, 8, "VDD", PinType.CONSTANT_1).layout();

        for (int x = 22; x <= 30; x++) {
            layout.setDiffusion(x, 8, Diffusion.P);
        }
        layout = ChipEditor.placePin(layout, 31, 8, "OUT", PinType.OUTPUT).layout();
        layout.setDiffusion(31, 8, Diffusion.P);

        layout = ChipEditor.placePin(layout, 0, 10, "GND", PinType.CONSTANT_0).layout();
        layout.setContactDiff(17, 10, true);
        layout = BlueprintTestKit.wire(layout, 0, 10, 17, 10);
        layout.setDiffusion(21, 10, Diffusion.N);
        layout.setContactDiff(21, 10, true);
        layout.setContactDiff(21, 8, true);
        layout = BlueprintTestKit.wire(layout, 21, 8, 21, 10);
        return layout;
    }
}
