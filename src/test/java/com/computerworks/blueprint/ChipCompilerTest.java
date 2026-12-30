package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChipCompilerTest {
    @Test
    void autoAssignMapsConstantsToSupplyAndPicksDip28() {
        ChipLayout layout = typedInverter();
        DipPinMap map = DipPackage.autoAssign(layout);
        assertEquals(DipPackage.VCC_PIN, map.packagePin(layout.pin(15, 0).index()));
        assertEquals(DipPackage.GND_PIN, map.packagePin(layout.pin(0, 4).index()));
        assertEquals(1, map.packagePin(layout.pin(16, 0).index()));
        assertEquals(2, map.packagePin(layout.pin(31, 2).index()));
        assertEquals(28, DipPackage.PINS);
        assertTrue(DipPackage.validate(layout, map) == null);
    }

    @Test
    void compileRefusesABlueprintWithoutSupplyPins() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.wire(layout, 0, 2, 31, 2);
        layout.setPin(new Pin(0, 2, 1, "IN", PinType.INPUT));
        layout.setPin(new Pin(31, 2, 2, "OUT", PinType.OUTPUT));
        ChipCompiler.Result result = ChipCompiler.compile("wire", layout);
        assertFalse(result.ok());
        assertEquals("message.computerworks.compile_supply", result.errorKey());
    }

    @Test
    void compiledInverterMatchesTheTableSimulator() {
        ChipLayout layout = typedInverter();
        CompiledChip chip = compile(layout);
        assertEquals(layout, chip.topologyLayout());
        assertInverter(layout, chip, LogicState.ZERO, LogicState.ONE);
        assertInverter(layout, chip, LogicState.ONE, LogicState.ZERO);
        assertInverter(layout, chip, LogicState.Z, LogicState.Z);
    }

    @Test
    void compiledNandMatchesEveryRow() {
        ChipLayout layout = typedNand();
        CompiledChip chip = compile(layout);
        assertNand(layout, chip, LogicState.ZERO, LogicState.ZERO, LogicState.ONE);
        assertNand(layout, chip, LogicState.ZERO, LogicState.ONE, LogicState.ONE);
        assertNand(layout, chip, LogicState.ONE, LogicState.ZERO, LogicState.ONE);
        assertNand(layout, chip, LogicState.ONE, LogicState.ONE, LogicState.ZERO);
    }

    @Test
    void compiledLatchKeepsStateLikeTheSimulator() {
        ChipLayout layout = typedLatch();
        CompiledChip chip = compile(layout);
        assertTrue(chip.sequential());
        CompiledChip.Runtime runtime = chip.runtime();
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);

        stepLatch(layout, chip, runtime, simulator, LogicState.ONE, LogicState.ZERO, LogicState.ONE);
        stepLatch(layout, chip, runtime, simulator, LogicState.ZERO, LogicState.ZERO, LogicState.ONE);
        stepLatch(layout, chip, runtime, simulator, LogicState.ZERO, LogicState.ONE, LogicState.ZERO);
        stepLatch(layout, chip, runtime, simulator, LogicState.ZERO, LogicState.ZERO, LogicState.ZERO);

        CompiledChip restored = CompiledChipCodec.read(CompiledChipCodec.write(chip));
        assertEquals(chip.transistorCount(), restored.transistorCount());
        assertEquals(layout, restored.topologyLayout());
    }

    @Test
    void compiledNmosStillBlocksOne() {
        ChipLayout layout = passFet();
        CompiledChip chip = compile(layout);
        CompiledChip.Runtime runtime = chip.runtime();
        int gate = DipPackage.resolved(layout).packagePin(layout.pin(8, 0).index());
        int in = DipPackage.resolved(layout).packagePin(layout.pin(0, 8).index());
        int out = DipPackage.resolved(layout).packagePin(layout.pin(31, 8).index());
        runtime.drivePackage(gate, LogicState.ONE);
        runtime.drivePackage(in, LogicState.ONE);
        runtime.settle();
        assertEquals(LogicState.Z, runtime.packageState(out));
        runtime.drivePackage(in, LogicState.ZERO);
        runtime.settle();
        assertEquals(LogicState.ZERO, runtime.packageState(out));
    }

    @Test
    void compileUsesTheAutoMapWhenTheBlueprintHasNone() {
        ChipLayout layout = typedInverter();
        assertTrue(layout.dipPinMap().isEmpty());
        ChipCompiler.Result result = ChipCompiler.compile("inv", layout);
        assertTrue(result.ok(), result.errorKey());
        assertEquals(4, result.chip().packagePins());
        assertEquals(4, result.chip().packagePin(indexOf(result.chip(), layout.pin(15, 0).index())));
        assertEquals(2, result.chip().packagePin(indexOf(result.chip(), layout.pin(0, 4).index())));
    }

    @Test
    void supplyShortIsADrcErrorAndRefusesCompile() {
        ChipLayout layout = typedInverter();
        layout = BlueprintTestKit.wire(layout, 15, 0, 15, 4);
        layout = BlueprintTestKit.wire(layout, 0, 4, 15, 4);
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertTrue(netlist.warnings().stream().anyMatch(warning -> warning.code() == DrcCode.SUPPLY_SHORT));
        ChipCompiler.Result result = ChipCompiler.compile("short", layout);
        assertFalse(result.ok());
        assertEquals("message.computerworks.compile_supply_short", result.errorKey());
    }

    @Test
    void inputShortedToASupplyIsAWarningAndStillCompiles() {
        ChipLayout layout = typedInverter();
        layout = BlueprintTestKit.wire(layout, 16, 0, 15, 0);
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        assertTrue(netlist.warnings().stream().anyMatch(warning -> warning.code() == DrcCode.INPUT_SUPPLY_SHORT));
        ChipCompiler.Result result = ChipCompiler.compile("tied", layout);
        assertTrue(result.ok(), result.errorKey());
    }

    @Test
    void chosenPackageSizeRoundTripsAndOldProgramsDefaultToDip28() {
        ChipLayout layout = typedInverter();
        layout.setPackagePins(8);
        ChipLayout restored = ChipLayout.fromBytes(layout.toBytes());
        assertEquals(8, restored.packagePins());
        ChipCompiler.Result result = ChipCompiler.compile("inv8", restored);
        assertTrue(result.ok(), result.errorKey());
        assertEquals(8, result.chip().packagePins());

        byte[] modern = CompiledChipCodec.write(result.chip());
        byte[] legacy = java.util.Arrays.copyOf(modern, modern.length - 2);
        CompiledChip old = CompiledChipCodec.read(legacy);
        assertEquals(28, old.packagePins());
    }

    @Test
    void inputThresholdsFollowTheSupply() {
        assertEquals(LogicState.ZERO, ChipSupply.readInput(1.4f, 0f, 5f));
        assertEquals(LogicState.ONE, ChipSupply.readInput(3.6f, 0f, 5f));
        assertEquals(LogicState.X, ChipSupply.readInput(2.5f, 0f, 5f));
        assertTrue(ChipSupply.inRange(15f));
        assertFalse(ChipSupply.inRange(5f));
    }

    @Test
    void dipMapRoundTripsOnTheBlueprint() {
        ChipLayout layout = typedInverter();
        layout.setDipPinMap(DipPackage.autoAssign(layout));
        ChipLayout restored = ChipLayout.fromBytes(layout.toBytes());
        assertEquals(layout.dipPinMap(), restored.dipPinMap());
        assertEquals(layout, restored);
    }

    private static void assertInverter(ChipLayout layout, CompiledChip chip, LogicState input, LogicState expected) {
        ChipLogicSimulator simulator = driven(layout);
        simulator.setDrive(16, 0, input);
        simulator.settle();
        CompiledChip.Runtime runtime = chip.runtime();
        driveSupplies(layout, runtime);
        runtime.drivePackage(packageOf(layout, 16, 0), input);
        runtime.settle();
        assertEquals(expected, simulator.pinState("OUT"));
        assertEquals(expected, runtime.packageState(packageOf(layout, 31, 2)));
    }

    private static void assertNand(ChipLayout layout, CompiledChip chip, LogicState a, LogicState b, LogicState expected) {
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        simulator.setDrive(4, 0, LogicState.ONE);
        simulator.setDrive(0, 20, LogicState.ZERO);
        simulator.setDrive(6, 0, a);
        simulator.setDrive(10, 0, b);
        simulator.settle();

        CompiledChip.Runtime runtime = chip.runtime();
        driveSupplies(layout, runtime);
        runtime.drivePackage(packageOf(layout, 6, 0), a);
        runtime.drivePackage(packageOf(layout, 10, 0), b);
        runtime.settle();
        assertEquals(expected, simulator.pinState("OUT"), "A=" + a.symbol() + " B=" + b.symbol());
        assertEquals(expected, runtime.packageState(packageOf(layout, 31, 12)));
    }

    private static void stepLatch(
            ChipLayout layout,
            CompiledChip chip,
            CompiledChip.Runtime runtime,
            ChipLogicSimulator simulator,
            LogicState s,
            LogicState r,
            LogicState expected
    ) {
        simulator.setDrive(18, 0, s);
        simulator.setDrive(6, 0, r);
        simulator.settle();
        driveSupplies(layout, runtime);
        runtime.drivePackage(packageOf(layout, 18, 0), s);
        runtime.drivePackage(packageOf(layout, 6, 0), r);
        runtime.settle();
        assertEquals(expected, simulator.pinState("Q"));
        assertEquals(expected, runtime.packageState(packageOf(layout, 29, 0)));
    }

    private static CompiledChip compile(ChipLayout layout) {
        layout.setDipPinMap(DipPackage.autoAssign(layout));
        ChipCompiler.Result result = ChipCompiler.compile("chip", layout);
        assertTrue(result.ok(), result.errorKey());
        return result.chip();
    }

    private static ChipLogicSimulator driven(ChipLayout layout) {
        ChipLogicSimulator simulator = new ChipLogicSimulator();
        simulator.load(layout);
        simulator.setDrive(15, 0, LogicState.ONE);
        simulator.setDrive(0, 4, LogicState.ZERO);
        return simulator;
    }

    private static void driveSupplies(ChipLayout layout, CompiledChip.Runtime runtime) {
        for (Pin pin : layout.pins()) {
            if (pin.type() == PinType.CONSTANT_1) {
                runtime.drivePackage(DipPackage.VCC_PIN, LogicState.ONE);
            } else if (pin.type() == PinType.CONSTANT_0) {
                runtime.drivePackage(DipPackage.GND_PIN, LogicState.ZERO);
            }
        }
    }

    private static int packageOf(ChipLayout layout, int x, int y) {
        return DipPackage.resolved(layout).packagePin(layout.pin(x, y).index());
    }

    private static int indexOf(CompiledChip chip, int pinIndex) {
        for (int slot = 0; slot < chip.pinCount(); slot++) {
            if (chip.pinIndex()[slot] == pinIndex) {
                return slot;
            }
        }
        throw new AssertionError("missing pin " + pinIndex);
    }

    private static ChipLayout typedInverter() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.stamp(layout, 16, 1, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 16, 4, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = ChipEditor.placePin(layout, 16, 0, "IN", PinType.INPUT).layout();
        layout = BlueprintTestKit.wire(layout, 15, 0, 15, 1);
        layout.setContactDiff(15, 1, true);
        layout = ChipEditor.placePin(layout, 15, 0, "VDD", PinType.CONSTANT_1).layout();
        layout = BlueprintTestKit.wire(layout, 0, 4, 15, 4);
        layout.setContactDiff(15, 4, true);
        layout = ChipEditor.placePin(layout, 0, 4, "GND", PinType.CONSTANT_0).layout();
        layout.setContactDiff(17, 1, true);
        layout.setContactDiff(17, 4, true);
        layout = BlueprintTestKit.wire(layout, 17, 1, 17, 4);
        layout = BlueprintTestKit.wire(layout, 17, 2, 31, 2);
        layout = ChipEditor.placePin(layout, 31, 2, "OUT", PinType.OUTPUT).layout();
        return layout;
    }

    private static ChipLayout typedNand() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.stamp(layout, 6, 6, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 10, 6, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 6, 16, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 10, 16, MosfetType.NMOS, Rotation.HORIZONTAL);
        for (int y = 0; y <= 15; y++) {
            layout.setGate(6, y, true);
            layout.setGate(10, y, true);
        }
        layout = ChipEditor.placePin(layout, 6, 0, "A", PinType.INPUT).layout();
        layout = ChipEditor.placePin(layout, 10, 0, "B", PinType.INPUT).layout();
        layout.setContactDiff(5, 6, true);
        layout.setContactDiff(9, 6, true);
        layout = BlueprintTestKit.wire(layout, 4, 0, 4, 4);
        layout = BlueprintTestKit.wire(layout, 4, 4, 5, 4);
        layout = BlueprintTestKit.wire(layout, 5, 4, 5, 6);
        layout = BlueprintTestKit.wire(layout, 4, 4, 9, 4);
        layout = BlueprintTestKit.wire(layout, 9, 4, 9, 6);
        layout = ChipEditor.placePin(layout, 4, 0, "VDD", PinType.CONSTANT_1).layout();
        layout.setContactDiff(11, 16, true);
        layout = BlueprintTestKit.wire(layout, 11, 16, 11, 20);
        layout = BlueprintTestKit.wire(layout, 0, 20, 11, 20);
        layout = ChipEditor.placePin(layout, 0, 20, "GND", PinType.CONSTANT_0).layout();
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
        layout = ChipEditor.placePin(layout, 31, 12, "OUT", PinType.OUTPUT).layout();
        return layout;
    }

    private static ChipLayout passFet() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, MosfetType.NMOS, Rotation.HORIZONTAL);
        for (int y = 0; y <= 7; y++) {
            layout.setGate(8, y, true);
        }
        layout = ChipEditor.placePin(layout, 8, 0, "G", PinType.INPUT).layout();
        layout.setContactDiff(7, 8, true);
        layout = BlueprintTestKit.wire(layout, 0, 8, 7, 8);
        layout = ChipEditor.placePin(layout, 0, 8, "IN", PinType.INPUT).layout();
        layout.setContactDiff(9, 8, true);
        layout = BlueprintTestKit.wire(layout, 9, 8, 31, 8);
        layout = ChipEditor.placePin(layout, 31, 8, "OUT", PinType.OUTPUT).layout();
        layout = ChipEditor.placePin(layout, 0, 2, "VDD", PinType.CONSTANT_1).layout();
        layout = ChipEditor.placePin(layout, 0, 3, "GND", PinType.CONSTANT_0).layout();
        return layout;
    }

    private static ChipLayout typedLatch() {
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
