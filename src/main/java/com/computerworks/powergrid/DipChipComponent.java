package com.computerworks.powergrid;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.patryk3211.powergrid.circuits.circuitboard.ComponentCircuitBuilder;
import org.patryk3211.powergrid.circuits.components.Component;
import org.patryk3211.powergrid.circuits.components.IComponentGoggleInformation;
import org.patryk3211.powergrid.circuits.components.properties.BooleanProperty;
import org.patryk3211.powergrid.circuits.schematic.ComponentFootprint;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.patryk3211.powergrid.circuits.thermal.ThermalBuilder;
import org.patryk3211.powergrid.electricity.sim.ElectricWire;
import org.patryk3211.powergrid.electricity.sim.SwitchedWire;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;

import com.computerworks.blueprint.ChipSupply;
import com.computerworks.blueprint.ChipText;
import com.computerworks.blueprint.CompiledChip;
import com.computerworks.blueprint.CompiledChipCodec;
import com.computerworks.blueprint.DipPackage;
import com.computerworks.blueprint.LogicState;
import com.computerworks.blueprint.PinType;
import com.google.common.collect.ImmutableCollection;

/**
 * DIP board component. Outputs are resistors to the rails. Inputs are read by threshold.
 * Sequential state is held only while the supply stays inside the working range.
 */
public final class DipChipComponent extends Component implements IComponentGoggleInformation {
    public static final ProgramProperty PROGRAM = new ProgramProperty();
    public static final BooleanProperty BURNT = new BooleanProperty("computerworks", "dip_burnt", false);

    static {
        BURNT.hidden();
    }

    private final int pins;
    private final Map<String, ComponentFootprint> labeled = new LinkedHashMap<>(8, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ComponentFootprint> eldest) {
            return size() > 16;
        }
    };

    public DipChipComponent(ComponentFootprint footprint, int pins) {
        super(footprint);
        this.pins = pins;
    }

    public int pins() {
        return pins;
    }

    public static ComponentFootprint footprint() {
        return footprint(DipPackage.PINS);
    }

    public static ComponentFootprint footprint(int pins) {
        return footprint(pins, null);
    }

    public static ComponentFootprint footprint(int pins, CompiledChip chip) {
        int height = DipPackage.footprintHeight(pins);
        ComponentFootprint.Builder builder = new ComponentFootprint.Builder(DipPackage.FOOTPRINT_WIDTH, height);
        String[] names = new String[pins + 1];
        boolean[] supply = new boolean[pins + 1];
        if (chip != null) {
            for (int slot = 0; slot < chip.pinCount(); slot++) {
                int packagePin = chip.packagePin(slot);
                if (packagePin < 1 || packagePin > pins) {
                    continue;
                }
                PinType type = chip.pinType(slot);
                if (type == PinType.CONSTANT_1 || type == PinType.CONSTANT_0) {
                    supply[packagePin] = true;
                } else if (names[packagePin] == null) {
                    names[packagePin] = chip.pinName(slot);
                }
            }
        }
        for (int pin = 1; pin <= pins; pin++) {
            int x = pin <= height ? 0 : DipPackage.FOOTPRINT_WIDTH - 1;
            int y = pin <= height ? pin - 1 : pins - pin;
            boolean rail = pin == DipPackage.vccPin(pins) || pin == DipPackage.gndPin(pins) || supply[pin];
            String shortName = ChipText.padLabel(pin, pins, names[pin], rail);
            String tip = names[pin] == null || names[pin].isBlank() ? shortName : names[pin];
            if (rail) {
                tip = shortName;
            }
            builder.addPad(x, y, pin - 1, net.minecraft.network.chat.Component.literal(tip), net.minecraft.network.chat.Component.literal(shortName));
        }
        return builder.withOutline().build();
    }

    @Override
    public ComponentFootprint footprint(PlacedComponent placed) {
        String program = placed.get(PROGRAM);
        if (program == null || program.isEmpty()) {
            return super.footprint(placed);
        }
        synchronized (labeled) {
            ComponentFootprint cached = labeled.get(program);
            if (cached != null) {
                return cached;
            }
        }
        try {
            CompiledChip chip = CompiledChipCodec.fromBase64(program);
            if (chip.packagePins() != pins) {
                return super.footprint(placed);
            }
            ComponentFootprint built = footprint(pins, chip);
            synchronized (labeled) {
                labeled.put(program, built);
            }
            return built;
        } catch (RuntimeException exception) {
            return super.footprint(placed);
        }
    }

    @Override
    protected void addProperties(ImmutableCollection.Builder<org.patryk3211.powergrid.circuits.components.properties.ComponentProperty<?>> properties) {
        properties.add(PROGRAM);
        properties.add(BURNT);
        properties.add(LABEL);
    }

    @Override
    public void bake(PlacedComponent placed, ComponentCircuitBuilder builder, ThermalBuilder.IEmitter thermals) {
        Runtime runtime = new Runtime();
        runtime.pinsOnPackage = pins;
        placed.customData = runtime;
        String program = placed.get(PROGRAM);
        if (program == null || program.isEmpty()) {
            return;
        }
        try {
            runtime.chip = CompiledChipCodec.fromBase64(program);
        } catch (RuntimeException exception) {
            return;
        }
        if (runtime.chip.packagePins() != pins) {
            runtime.chip = null;
            return;
        }
        runtime.logic = runtime.chip.runtime();
        runtime.names = new String[runtime.chip.pinCount()];
        for (int slot = 0; slot < runtime.chip.pinCount(); slot++) {
            runtime.names[slot] = runtime.chip.pinName(slot);
        }
        FloatingNode vcc = builder.terminalNode(DipPackage.vccPin(pins) - 1);
        FloatingNode gnd = builder.terminalNode(DipPackage.gndPin(pins) - 1);
        runtime.vcc = vcc;
        runtime.gnd = gnd;
        for (int pin = 1; pin <= pins; pin++) {
            runtime.pins.add(builder.terminalNode(pin - 1));
        }
        for (int slot = 0; slot < runtime.chip.pinCount(); slot++) {
            if (runtime.chip.pinType(slot) != PinType.OUTPUT) {
                continue;
            }
            int node = runtime.chip.packagePin(slot) - 1;
            FloatingNode out = builder.terminalNode(node);
            SwitchedWire high = builder.connectSwitch(ChipSupply.OUTPUT_OHMS, vcc, out, false);
            SwitchedWire low = builder.connectSwitch(ChipSupply.OUTPUT_OHMS, out, gnd, false);
            placed.add(high);
            placed.add(low);
            runtime.high.add(high);
            runtime.low.add(low);
            runtime.outputSlot.add(slot);
        }
        float amps = Math.max(runtime.chip.switchingAmps(), 0.0001f);
        float ohms = ChipSupply.NOMINAL_VOLTS / amps;
        ElectricWire switching = builder.connect(ohms, vcc, gnd);
        placed.add(switching);
        // Idle internal-conflict path. Resistance drops to a shoot-through value while an
        // internal net is X and that conflict is not already on an output driver.
        ElectricWire internal = builder.connect(1_000_000_000f, vcc, gnd);
        placed.add(internal);
        runtime.internalConflict = internal;
        ThermalBuilder thermal = thermals.builder()
                .setThermalMass(0.05f)
                .setMaxPower(0.5f, 125f)
                .setOverheatTemperature(OVERHEAT_CELSIUS);
        thermal.addHeatSource(switching);
        thermal.addHeatSource(internal);
        for (int i = 0; i < runtime.high.size(); i++) {
            thermal.addHeatSource(runtime.high.get(i));
            thermal.addHeatSource(runtime.low.get(i));
        }
    }

    /** Smoke starts 50 °C below this, matching Power Grid's client smoke window. */
    public static final float OVERHEAT_CELSIUS = 125f;
    public static final float SMOKE_CELSIUS = OVERHEAT_CELSIUS - 50f;
    /** Two closed 47 ohm drivers in series across the rails. */
    public static final float SHOOT_THROUGH_OHMS = ChipSupply.OUTPUT_OHMS * 2f;

    @Override
    public boolean tick(PlacedComponent placed) {
        if (!(placed.customData instanceof Runtime runtime) || runtime.logic == null || runtime.vcc == null) {
            return true;
        }
        if (placed.getWorld() != null && placed.isClient()) {
            return true;
        }
        simulate(placed, runtime);
        return true;
    }

    private static void simulate(PlacedComponent placed, Runtime runtime) {
        if (burnt(placed) || placed.destroyed) {
            release(runtime);
            return;
        }
        float vcc = (float) runtime.vcc.getVoltage();
        float gnd = (float) runtime.gnd.getVoltage();
        float rail = vcc - gnd;
        if (ChipSupply.reversed(rail)) {
            burn(placed, runtime);
            return;
        }
        boolean powered = ChipSupply.inRange(rail);
        if (!powered) {
            if (runtime.powered) {
                runtime.logic.losePower();
                runtime.powered = false;
            }
        } else {
            driveInputs(runtime, gnd, vcc);
            if (!runtime.powered) {
                runtime.powerCycles++;
                runtime.logic.powerUp(runtime.powerCycles * 0x9E3779B97F4A7C15L ^ System.nanoTime());
                runtime.powered = true;
            } else {
                runtime.logic.settle();
            }
        }
        for (int i = 0; i < runtime.outputSlot.size(); i++) {
            int slot = runtime.outputSlot.get(i);
            LogicState state = powered ? runtime.logic.packageState(runtime.chip.packagePin(slot)) : LogicState.Z;
            // X closes both drivers. The solver then sees about Vrail^2/94 W of shoot-through.
            boolean conflict = state == LogicState.X;
            drive(runtime.high.get(i), state == LogicState.ONE || conflict);
            drive(runtime.low.get(i), state == LogicState.ZERO || conflict);
        }
        driveInternalConflict(runtime, powered);
    }

    private static void driveInternalConflict(Runtime runtime, boolean powered) {
        if (runtime.internalConflict == null) {
            return;
        }
        int conflicts = powered && runtime.logic != null ? runtime.logic.internalConflictCount() : 0;
        float ohms = conflicts <= 0 ? 1_000_000_000f : SHOOT_THROUGH_OHMS / conflicts;
        runtime.internalConflict.setResistance(ohms);
    }

    private static boolean burnt(PlacedComponent placed) {
        return Boolean.TRUE.equals(placed.get(BURNT));
    }

    private static void burn(PlacedComponent placed, Runtime runtime) {
        placed.set(BURNT, true);
        placed.notifyClients(BURNT);
        release(runtime);
        var level = placed.getWorld();
        var pos = placed.getPos();
        if (level instanceof net.minecraft.server.level.ServerLevel server && pos != null) {
            server.sendParticles(
                    net.minecraft.core.particles.ParticleTypes.SMOKE,
                    pos.getX() + 0.5,
                    pos.getY() + 0.4,
                    pos.getZ() + 0.5,
                    16,
                    0.25,
                    0.15,
                    0.25,
                    0.01
            );
            level.playSound(
                    null,
                    pos,
                    net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
                    net.minecraft.sounds.SoundSource.BLOCKS,
                    0.7f,
                    1.3f
            );
        }
    }

    private static void release(Runtime runtime) {
        if (runtime.powered) {
            runtime.logic.losePower();
            runtime.powered = false;
        }
        for (int i = 0; i < runtime.high.size(); i++) {
            drive(runtime.high.get(i), false);
            drive(runtime.low.get(i), false);
        }
        if (runtime.internalConflict != null) {
            runtime.internalConflict.setResistance(1_000_000_000f);
        }
    }

    private static void driveInputs(Runtime runtime, float gnd, float vcc) {
        for (int slot = 0; slot < runtime.chip.pinCount(); slot++) {
            if (runtime.chip.pinType(slot) != PinType.INPUT) {
                continue;
            }
            int packagePin = runtime.chip.packagePin(slot);
            FloatingNode node = packagePin >= 1 && packagePin <= runtime.pins.size()
                    ? runtime.pins.get(packagePin - 1)
                    : null;
            LogicState read = node == null
                    ? LogicState.Z
                    : ChipSupply.readInput((float) node.getVoltage(), gnd, vcc);
            runtime.logic.drivePackage(packagePin, read);
        }
    }

    @Override
    public boolean addToGoggleTooltip(PlacedComponent placed, List<net.minecraft.network.chat.Component> tooltip, boolean sneaking) {
        tooltip.add(net.minecraft.network.chat.Component.translatable("goggle.computerworks.dip.package", pins));
        if (!(placed.customData instanceof Runtime runtime) || runtime.chip == null || runtime.vcc == null) {
            tooltip.add(net.minecraft.network.chat.Component.translatable("goggle.computerworks.dip.unprogrammed"));
            return true;
        }
        if (burnt(placed) || placed.destroyed) {
            tooltip.add(net.minecraft.network.chat.Component.translatable("goggle.computerworks.dip.burnt"));
            return true;
        }
        float vcc = (float) runtime.vcc.getVoltage();
        float gnd = (float) runtime.gnd.getVoltage();
        float rail = vcc - gnd;
        boolean powered = ChipSupply.inRange(rail);
        if (placed.getWorld() != null && placed.isClient() && powered && runtime.logic != null && !runtime.pins.isEmpty()) {
            driveInputs(runtime, gnd, vcc);
            runtime.logic.settle();
        }
        tooltip.add(net.minecraft.network.chat.Component.translatable(
                powered ? "goggle.computerworks.dip.powered" : "goggle.computerworks.dip.unpowered",
                ChipText.volts(rail)
        ));
        for (int slot = 0; slot < runtime.chip.pinCount(); slot++) {
            PinType type = runtime.chip.pinType(slot);
            if (type != PinType.INPUT && type != PinType.OUTPUT) {
                continue;
            }
            int packagePin = runtime.chip.packagePin(slot);
            FloatingNode node = packagePin >= 1 && packagePin <= runtime.pins.size() ? runtime.pins.get(packagePin - 1) : null;
            float volts = node == null ? 0f : (float) node.getVoltage();
            String name = runtime.names != null && slot < runtime.names.length && runtime.names[slot] != null && !runtime.names[slot].isBlank()
                    ? runtime.names[slot]
                    : Integer.toString(packagePin);
            if (type == PinType.INPUT) {
                LogicState read = powered ? ChipSupply.readInput(volts, gnd, vcc) : LogicState.Z;
                tooltip.add(net.minecraft.network.chat.Component.translatable(
                        "goggle.computerworks.dip.input",
                        packagePin,
                        name,
                        ChipText.volts(volts - gnd),
                        ChipText.state(read)
                ));
            } else {
                boolean high = false;
                boolean low = false;
                for (int i = 0; i < runtime.outputSlot.size(); i++) {
                    if (runtime.outputSlot.get(i) == slot) {
                        high = runtime.high.get(i).getState();
                        low = runtime.low.get(i).getState();
                    }
                }
                LogicState state = powered ? ChipSupply.readInput(volts, gnd, vcc) : LogicState.Z;
                tooltip.add(net.minecraft.network.chat.Component.translatable(
                        "goggle.computerworks.dip.output",
                        packagePin,
                        name,
                        ChipText.volts(volts - gnd),
                        ChipText.state(state),
                        high && low ? "X" : high ? "H" : low ? "L" : "-"
                ));
            }
        }
        return true;
    }

    /**
     * Apply the switch state and force the solver to see it. A plain setState is ignored
     * when the state flag already matches, so a conductance update dropped while the
     * network was dirty would otherwise leave a 47 ohm driver stuck open. The pin then
     * sits on the switching-load divider, about 12 kOhm into the 10 kOhm load.
     */
    private static void drive(SwitchedWire wire, boolean on) {
        wire.setResistance(ChipSupply.OUTPUT_OHMS);
        if (wire.getState() == on) {
            wire.setState(!on);
        }
        wire.setState(on);
    }

    static final class Runtime {
        CompiledChip chip;
        CompiledChip.Runtime logic;
        FloatingNode vcc;
        FloatingNode gnd;
        int pinsOnPackage;
        boolean powered;
        long powerCycles;
        String[] names = new String[0];
        final java.util.List<SwitchedWire> high = new java.util.ArrayList<>();
        final java.util.List<SwitchedWire> low = new java.util.ArrayList<>();
        final java.util.List<Integer> outputSlot = new java.util.ArrayList<>();
        final java.util.List<FloatingNode> pins = new java.util.ArrayList<>();
        ElectricWire internalConflict;
    }
}
