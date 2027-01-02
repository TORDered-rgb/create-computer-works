package com.computerworks.powergrid;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.circuits.thermal.ThermalUnit;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.INode;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;

import com.computerworks.blueprint.ChipCompiler;
import com.computerworks.blueprint.ChipEditor;
import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.ChipSupply;
import com.computerworks.blueprint.CompiledChip;
import com.computerworks.blueprint.CompiledChipCodec;
import com.computerworks.blueprint.EditResult;
import com.computerworks.blueprint.LogicState;
import com.computerworks.blueprint.MosfetType;
import com.computerworks.blueprint.PinType;
import com.computerworks.blueprint.PlaytestFixesTest;
import com.computerworks.blueprint.Rotation;

import net.minecraft.core.BlockPos;

/**
 * Bakes a real Power Grid network and ticks the chip ThermalUnit.
 * Runs in a child JVM so Power Grid and this mod share one classloader.
 */
public final class ConflictHeatProbe {
    private ConflictHeatProbe() {
    }

    public static void main(String[] args) {
        Rig conflict = rig(ChipCompiler.compile("conflict", conflictLayout()).chip());
        conflict.driveConflict(true);
        conflict.settle();
        if (!conflict.bothDriversClosed()) {
            throw new IllegalStateException("conflict did not close both output drivers");
        }
        float power = conflict.driverPower();
        System.out.println("POWER=" + power);
        if (!(power > 2.0f && power < 2.8f)) {
            throw new IllegalStateException("shoot-through power was " + power + " W");
        }

        conflict.thermalTick();
        System.out.println("GLITCH_TEMP=" + conflict.temperature());
        if (conflict.temperature() >= DipChipComponent.SMOKE_CELSIUS || conflict.overheated()) {
            throw new IllegalStateException("one conflict tick smoked or burned at " + conflict.temperature());
        }

        int smokeAt = -1;
        int burnAt = -1;
        for (int tick = 2; tick <= 160; tick++) {
            conflict.settle();
            conflict.thermalTick();
            if (smokeAt < 0 && conflict.temperature() >= DipChipComponent.SMOKE_CELSIUS) {
                smokeAt = tick;
            }
            if (conflict.overheated()) {
                burnAt = tick;
                break;
            }
        }
        System.out.println("SMOKE_TICK=" + smokeAt);
        System.out.println("BURN_TICK=" + burnAt);
        System.out.println("END_TEMP=" + conflict.temperature());
        if (smokeAt < 0 || burnAt < 0 || burnAt <= smokeAt) {
            throw new IllegalStateException("sustained conflict did not smoke then burn");
        }

        Rig normal = rig(ChipCompiler.compile("latch", PlaytestFixesTest.latch()).chip());
        normal.holdLatch();
        for (int tick = 0; tick < 40; tick++) {
            normal.settle();
            normal.thermalTick();
        }
        System.out.println("NORMAL_TEMP=" + normal.temperature());
        if (normal.temperature() >= DipChipComponent.SMOKE_CELSIUS || normal.overheated()) {
            throw new IllegalStateException("normal operation heated to " + normal.temperature());
        }
        if (normal.bothDriversClosed()) {
            throw new IllegalStateException("normal operation closed both drivers");
        }
    }

    private static Rig rig(CompiledChip chip) {
        DipChipComponent component = new DipChipComponent(DipChipComponent.footprint(chip.packagePins(), chip), chip.packagePins());
        PlacedComponent placed = new PlacedComponent(component, 0, 0, UUID.randomUUID());
        placed.set(DipChipComponent.PROGRAM, CompiledChipCodec.toBase64(chip));
        placed.withWorld(() -> null, BlockPos.ZERO);
        FloatingNode[] pins = new FloatingNode[chip.packagePins()];
        List<INode> internal = new ArrayList<>();
        List<AbstractElectricWire> wires = new ArrayList<>();
        for (int i = 0; i < pins.length; i++) {
            pins[i] = new FloatingNode();
            internal.add(pins[i]);
        }
        ComponentCircuitBuilder builder = new ComponentCircuitBuilder(BlockPos.ZERO, index -> pins[index], internal, wires);
        ThermalBuilder[] built = new ThermalBuilder[1];
        component.bake(placed, builder, () -> {
            built[0] = new ThermalBuilder(UUID.randomUUID(), 0);
            return built[0];
        });
        ThermalUnit unit = built[0].build();
        unit.setAmbientTemperature(22f);
        unit.setTemperature(22f);

        FloatingNode vcc = pins[chip.packagePins() - 1];
        FloatingNode gnd = pins[chip.packagePins() / 2 - 1];
        ElectricalNetwork network = new ElectricalNetwork(false);
        for (FloatingNode pin : pins) {
            network.addNode(pin);
        }
        VoltageSourceCoupling source = new VoltageSourceCoupling(vcc, null, 0.001f);
        source.setVoltage(15.0);
        network.addNode(source);
        network.addWire(new ElectricWire(0.001f, gnd, null));
        for (AbstractElectricWire wire : wires) {
            network.addWire(wire);
        }
        for (int pin = 1; pin <= pins.length; pin++) {
            FloatingNode node = pins[pin - 1];
            if (node != vcc && node != gnd) {
                network.addWire(new ElectricWire(1_000_000f, node, gnd));
            }
        }
        return new Rig(component, placed, chip, pins, network, unit, vcc, gnd);
    }

    private static ChipLayout conflictLayout() {
        ChipLayout layout = ChipLayout.empty();
        layout = stamp(layout, 16, 2, MosfetType.PMOS);
        layout = stamp(layout, 16, 8, MosfetType.NMOS);
        layout = ChipEditor.placePin(layout, 8, 0, "B", PinType.INPUT).layout();
        layout = ChipEditor.placePin(layout, 20, 0, "A", PinType.INPUT).layout();
        layout = ChipEditor.placePin(layout, 15, 0, "VDD", PinType.CONSTANT_1).layout();
        layout = ChipEditor.placePin(layout, 0, 8, "GND", PinType.CONSTANT_0).layout();
        layout = ChipEditor.placePin(layout, 31, 5, "OUT", PinType.OUTPUT).layout();
        layout.setContactDiff(15, 2, true);
        layout = wire(layout, 15, 0, 15, 2);
        layout.setContactDiff(15, 8, true);
        layout = wire(layout, 0, 8, 15, 8);
        layout.setGate(16, 1, true);
        layout = poly(layout, 8, 0, 8, 1);
        layout = poly(layout, 8, 1, 16, 1);
        layout.setGate(16, 9, true);
        layout = poly(layout, 20, 0, 20, 9);
        layout = poly(layout, 20, 9, 16, 9);
        layout.setContactDiff(17, 2, true);
        layout.setContactDiff(17, 8, true);
        layout = wire(layout, 17, 2, 17, 8);
        layout = wire(layout, 17, 5, 31, 5);
        return layout;
    }

    private static ChipLayout stamp(ChipLayout layout, int x, int y, MosfetType type) {
        EditResult result = ChipEditor.placeMosfet(layout, x, y, type, Rotation.HORIZONTAL);
        if (!result.applied()) {
            throw new IllegalStateException(result.messageKey());
        }
        return result.layout();
    }

    private static ChipLayout wire(ChipLayout layout, int x0, int y0, int x1, int y1) {
        EditResult result = ChipEditor.traceConductor(layout, 0, x0, y0, x1, y1);
        if (!result.applied() && result.messageKey() != null) {
            throw new IllegalStateException(result.messageKey());
        }
        return result.layout();
    }

    private static ChipLayout poly(ChipLayout layout, int x0, int y0, int x1, int y1) {
        EditResult result = ChipEditor.tracePoly(layout, x0, y0, x1, y1);
        if (!result.applied() && result.messageKey() != null) {
            throw new IllegalStateException(result.messageKey());
        }
        return result.layout();
    }

    private static final class Rig {
        final DipChipComponent component;
        final PlacedComponent placed;
        final CompiledChip chip;
        final FloatingNode[] pins;
        final ElectricalNetwork network;
        final ThermalUnit unit;
        final FloatingNode vcc;
        final FloatingNode gnd;
        final List<ElectricWire> ties = new ArrayList<>();

        Rig(
                DipChipComponent component,
                PlacedComponent placed,
                CompiledChip chip,
                FloatingNode[] pins,
                ElectricalNetwork network,
                ThermalUnit unit,
                FloatingNode vcc,
                FloatingNode gnd
        ) {
            this.component = component;
            this.placed = placed;
            this.chip = chip;
            this.pins = pins;
            this.network = network;
            this.unit = unit;
            this.vcc = vcc;
            this.gnd = gnd;
        }

        void driveConflict(boolean conflict) {
            retie("A", conflict ? vcc : gnd);
            retie("B", conflict ? gnd : vcc);
        }

        void holdLatch() {
            // Leave the compiled latch powered. Exact pin names vary; tie every input low.
            for (int slot = 0; slot < chip.pinCount(); slot++) {
                if (chip.pinType(slot) == PinType.INPUT) {
                    int pin = chip.packagePin(slot);
                    ElectricWire tie = new ElectricWire(0.001f, pins[pin - 1], gnd);
                    network.addWire(tie);
                    ties.add(tie);
                }
            }
        }

        void settle() {
            network.calculate(8);
            component.tick(placed);
            network.calculate(8);
        }

        void thermalTick() {
            unit.tick(1f);
        }

        float temperature() {
            return unit.getTemperature();
        }

        boolean overheated() {
            return unit.hasOverheated();
        }

        boolean bothDriversClosed() {
            DipChipComponent.Runtime runtime = (DipChipComponent.Runtime) placed.customData;
            for (int i = 0; i < runtime.high.size(); i++) {
                if (runtime.high.get(i).getState() && runtime.low.get(i).getState()) {
                    return true;
                }
            }
            return false;
        }

        float driverPower() {
            DipChipComponent.Runtime runtime = (DipChipComponent.Runtime) placed.customData;
            double power = 0;
            for (int i = 0; i < runtime.high.size(); i++) {
                power += runtime.high.get(i).power();
                power += runtime.low.get(i).power();
            }
            return (float) power;
        }

        private void retie(String name, FloatingNode rail) {
            int pin = pinNamed(name);
            ElectricWire tie = new ElectricWire(0.001f, pins[pin - 1], rail);
            network.addWire(tie);
            ties.add(tie);
        }

        private int pinNamed(String name) {
            for (int slot = 0; slot < chip.pinCount(); slot++) {
                if (name.equals(chip.pinName(slot))) {
                    return chip.packagePin(slot);
                }
            }
            throw new IllegalStateException("missing pin " + name);
        }
    }
}
