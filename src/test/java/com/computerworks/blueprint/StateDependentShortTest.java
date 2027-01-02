package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * A PMOS pull-up and an NMOS pull-down can both be on for one input combination.
 * DRC only rejects a constant supply short, so this schematic still compiles.
 */
class StateDependentShortTest {
    @Test
    void compiledConflictStaysXAndLeavesBothOutputDriversOff() {
        ChipLayout layout = conflict();
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertFalse(netlist.warnings().stream().anyMatch(warning -> warning.code() == DrcCode.SUPPLY_SHORT));

        ChipCompiler.Result compiled = ChipCompiler.compile("conflict", layout);
        assertTrue(compiled.ok(), compiled.errorKey());
        CompiledChip chip = compiled.chip();
        CompiledChip.Runtime runtime = chip.runtime();

        drive(chip, runtime, "A", LogicState.ZERO);
        drive(chip, runtime, "B", LogicState.ONE);
        runtime.settle();
        assertEquals(LogicState.Z, output(chip, runtime));

        drive(chip, runtime, "A", LogicState.ONE);
        drive(chip, runtime, "B", LogicState.ZERO);
        runtime.settle();
        LogicState conflicted = output(chip, runtime);
        assertEquals(LogicState.X, conflicted);

        // DipChipComponent.simulate closes the high switch only for ONE and the low switch only for ZERO.
        assertFalse(conflicted == LogicState.ONE);
        assertFalse(conflicted == LogicState.ZERO);

        CompiledChip restored = CompiledChipCodec.read(CompiledChipCodec.write(chip));
        CompiledChip.Runtime again = restored.runtime();
        drive(restored, again, "A", LogicState.ONE);
        drive(restored, again, "B", LogicState.ZERO);
        again.settle();
        assertEquals(LogicState.X, output(restored, again));
    }

    private static void drive(CompiledChip chip, CompiledChip.Runtime runtime, String name, LogicState state) {
        for (int slot = 0; slot < chip.pinCount(); slot++) {
            if (name.equals(chip.pinName(slot))) {
                runtime.drivePackage(chip.packagePin(slot), state);
                return;
            }
        }
        throw new AssertionError("missing pin " + name);
    }

    private static LogicState output(CompiledChip chip, CompiledChip.Runtime runtime) {
        for (int slot = 0; slot < chip.pinCount(); slot++) {
            if (chip.pinType(slot) == PinType.OUTPUT) {
                return runtime.packageState(chip.packagePin(slot));
            }
        }
        throw new AssertionError("missing output");
    }

    private static ChipLayout conflict() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.stamp(layout, 16, 2, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 16, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = ChipEditor.placePin(layout, 8, 0, "B", PinType.INPUT).layout();
        layout = ChipEditor.placePin(layout, 20, 0, "A", PinType.INPUT).layout();
        layout = ChipEditor.placePin(layout, 15, 0, "VDD", PinType.CONSTANT_1).layout();
        layout = ChipEditor.placePin(layout, 0, 8, "GND", PinType.CONSTANT_0).layout();
        layout = ChipEditor.placePin(layout, 31, 5, "OUT", PinType.OUTPUT).layout();

        layout.setContactDiff(15, 2, true);
        layout = BlueprintTestKit.wire(layout, 15, 0, 15, 2);
        layout.setContactDiff(15, 8, true);
        layout = BlueprintTestKit.wire(layout, 0, 8, 15, 8);

        layout.setGate(16, 1, true);
        layout = poly(layout, 8, 0, 8, 1);
        layout = poly(layout, 8, 1, 16, 1);
        layout.setGate(16, 9, true);
        layout = poly(layout, 20, 0, 20, 9);
        layout = poly(layout, 20, 9, 16, 9);

        layout.setContactDiff(17, 2, true);
        layout.setContactDiff(17, 8, true);
        layout = BlueprintTestKit.wire(layout, 17, 2, 17, 8);
        layout = BlueprintTestKit.wire(layout, 17, 5, 31, 5);
        return layout;
    }

    private static ChipLayout poly(ChipLayout layout, int x0, int y0, int x1, int y1) {
        EditResult result = ChipEditor.tracePoly(layout, x0, y0, x1, y1);
        if (!result.applied() && result.messageKey() != null) {
            throw new AssertionError(result.messageKey());
        }
        return result.layout();
    }
}
