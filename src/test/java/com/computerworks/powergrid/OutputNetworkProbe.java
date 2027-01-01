package com.computerworks.powergrid;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.INode;
import org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling;

import com.computerworks.blueprint.ChipCompiler;
import com.computerworks.blueprint.ChipSupply;
import com.computerworks.blueprint.CompiledChip;
import com.computerworks.blueprint.CompiledChipCodec;
import com.computerworks.blueprint.PinType;
import com.computerworks.blueprint.PlaytestFixesTest;

import net.minecraft.core.BlockPos;

/**
 * Runs outside the NeoForge test classloader. That loader splits Power Grid
 * onto the app loader, and {@link DipChipComponent} cannot link across it.
 */
public final class OutputNetworkProbe {
    private OutputNetworkProbe() {
    }

    public static void main(String[] args) {
        CompiledChip chip = ChipCompiler.compile("latch", PlaytestFixesTest.latch()).chip();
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
        component.bake(placed, builder, () -> new ThermalBuilder(UUID.randomUUID(), 0));

        DipChipComponent.Runtime runtime = (DipChipComponent.Runtime) placed.customData;
        int outputPin = -1;
        for (int slot = 0; slot < chip.pinCount(); slot++) {
            if (chip.pinType(slot) == PinType.OUTPUT) {
                outputPin = chip.packagePin(slot);
                break;
            }
        }
        if (outputPin < 1) {
            throw new IllegalStateException("compiled latch has no output pin");
        }

        SwitchedWire high = runtime.high.get(0);
        FloatingNode vcc = pins[chip.packagePins() - 1];
        FloatingNode gnd = pins[chip.packagePins() / 2 - 1];
        FloatingNode out = pins[outputPin - 1];
        if (high.getResistance() != ChipSupply.OUTPUT_OHMS) {
            throw new IllegalStateException("output switch resistance is " + high.getResistance());
        }
        boolean tiedToSupply = high.getNode1() == vcc || high.getNode2() == vcc;
        boolean tiedToOutput = high.getNode1() == out || high.getNode2() == out;
        if (!tiedToSupply || !tiedToOutput) {
            throw new IllegalStateException("high switch is not between the supply pin and the output pin");
        }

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
        FloatingNode other = pins[chip.packagePin(outputSlot(chip, 1)) - 1];
        network.addWire(new ElectricWire(10_000f, out, gnd));
        network.addWire(new ElectricWire(10_000f, other, gnd));
        for (int pin = 1; pin <= pins.length; pin++) {
            FloatingNode node = pins[pin - 1];
            if (node != vcc && node != gnd && node != out && node != other && pin != 1 && pin != 2) {
                network.addWire(new ElectricWire(1_000_000f, node, gnd));
            }
        }
        // Hold the latch inputs. R is package pin 1, S is package pin 2.
        network.addWire(new ElectricWire(0.001f, pins[0], vcc));
        network.addWire(new ElectricWire(0.001f, pins[1], gnd));
        network.calculate(8);

        component.tick(placed);
        network.calculate(8);

        double first = out.getVoltage() - gnd.getVoltage();
        double second = other.getVoltage() - gnd.getVoltage();
        double volts = Math.max(first, second);
        double low = Math.min(first, second);
        System.out.println("VOUT=" + volts);
        System.out.println("VLOW=" + low);
        System.out.println("HIGH=" + (runtime.high.get(0).getState() || runtime.high.get(1).getState()));
        System.out.println("SWITCHING=" + (ChipSupply.NOMINAL_VOLTS / chip.switchingAmps()));
        System.out.println("VCC=" + (vcc.getVoltage() - gnd.getVoltage()));
        if (!(volts > 14.5)) {
            throw new IllegalStateException("high output into 10 kOhm was " + volts + " V");
        }
        if (!(low < 0.5)) {
            throw new IllegalStateException("low output into 10 kOhm was " + low + " V");
        }
    }

    private static int outputSlot(CompiledChip chip, int ordinal) {
        int seen = 0;
        for (int slot = 0; slot < chip.pinCount(); slot++) {
            if (chip.pinType(slot) == PinType.OUTPUT) {
                if (seen == ordinal) {
                    return slot;
                }
                seen++;
            }
        }
        throw new IllegalStateException("missing output " + ordinal);
    }
}
