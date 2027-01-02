package com.computerworks.blueprint;

import java.util.Arrays;
import java.util.Random;

/**
 * Black-box DIP chip. The switch-level netlist matches {@link ChipLogicSimulator}, including
 * the hard NMOS/PMOS pass rules and Z/X. {@link #topology()} keeps the source layout for a
 * later microscope view.
 */
public final class CompiledChip {
    private final String name;
    private final byte[] topology;
    private final int netCount;
    private final byte[] transistorType;
    private final int[] terminalA;
    private final int[] terminalB;
    private final int[] gateNet;
    private final int[] pinIndex;
    private final int[] pinNet;
    private final byte[] pinType;
    private final int[] pinPackage;
    private final float switchingAmps;
    private final boolean sequential;
    private final int packagePins;
    private final LidMarkings markings;

    CompiledChip(
            String name,
            byte[] topology,
            int netCount,
            byte[] transistorType,
            int[] terminalA,
            int[] terminalB,
            int[] gateNet,
            int[] pinIndex,
            int[] pinNet,
            byte[] pinType,
            int[] pinPackage,
            float switchingAmps,
            boolean sequential,
            int packagePins
    ) {
        this(
                name, topology, netCount, transistorType, terminalA, terminalB, gateNet,
                pinIndex, pinNet, pinType, pinPackage, switchingAmps, sequential, packagePins,
                LidMarkings.empty()
        );
    }

    CompiledChip(
            String name,
            byte[] topology,
            int netCount,
            byte[] transistorType,
            int[] terminalA,
            int[] terminalB,
            int[] gateNet,
            int[] pinIndex,
            int[] pinNet,
            byte[] pinType,
            int[] pinPackage,
            float switchingAmps,
            boolean sequential,
            int packagePins,
            LidMarkings markings
    ) {
        this.name = name == null ? "" : name;
        this.topology = topology.clone();
        this.netCount = netCount;
        this.transistorType = transistorType;
        this.terminalA = terminalA;
        this.terminalB = terminalB;
        this.gateNet = gateNet;
        this.pinIndex = pinIndex;
        this.pinNet = pinNet;
        this.pinType = pinType;
        this.pinPackage = pinPackage;
        this.switchingAmps = switchingAmps;
        this.sequential = sequential;
        this.packagePins = DipPackage.validSize(packagePins) ? packagePins : DipPackage.PINS;
        this.markings = markings == null ? LidMarkings.empty() : markings;
    }

    public LidMarkings markings() {
        return markings;
    }

    public String name() {
        return name;
    }

    public byte[] topology() {
        return topology.clone();
    }

    public ChipLayout topologyLayout() {
        return ChipLayout.fromBytes(topology);
    }

    public int netCount() {
        return netCount;
    }

    public int transistorCount() {
        return transistorType.length;
    }

    public int pinCount() {
        return pinIndex.length;
    }

    public float switchingAmps() {
        return switchingAmps;
    }

    public boolean sequential() {
        return sequential;
    }

    public int packagePins() {
        return packagePins;
    }

    public int packagePin(int slot) {
        return pinPackage[slot];
    }

    public PinType pinType(int slot) {
        return PinType.byId(pinType[slot] & 0xFF);
    }

    public int pinNet(int slot) {
        return pinNet[slot];
    }

    public int pinIndex(int slot) {
        return pinIndex[slot];
    }

    /** Blueprint name for a compiled pin slot, or an empty string when the topology has none. */
    public String pinName(int slot) {
        if (slot < 0 || slot >= pinIndex.length) {
            return "";
        }
        try {
            int index = pinIndex[slot];
            for (Pin pin : topologyLayout().pins()) {
                if (pin.index() == index) {
                    return pin.name();
                }
            }
        } catch (RuntimeException ignored) {
            return "";
        }
        return "";
    }

    byte[] transistorType() {
        return transistorType;
    }

    int[] terminalA() {
        return terminalA;
    }

    int[] terminalB() {
        return terminalB;
    }

    int[] gateNet() {
        return gateNet;
    }

    int[] pinIndex() {
        return pinIndex;
    }

    byte[] pinTypeRaw() {
        return pinType;
    }

    int[] pinPackageRaw() {
        return pinPackage;
    }

    int[] pinNetRaw() {
        return pinNet;
    }

    public Runtime runtime() {
        return new Runtime(this);
    }

    /** Stateful evaluator. Call {@link #settle()} after changing package drives. */
    public static final class Runtime {
        private final CompiledChip chip;
        private final LogicState[] netState;
        private final LogicState[] packageDrive;

        private Runtime(CompiledChip chip) {
            this.chip = chip;
            this.netState = filled(chip.netCount, LogicState.Z);
            this.packageDrive = filled(DipPackage.MAX_PINS + 1, LogicState.Z);
            settle();
        }

        public void drivePackage(int packagePin, LogicState state) {
            if (!DipPackage.validPin(chip.packagePins, packagePin)) {
                return;
            }
            packageDrive[packagePin] = state == null ? LogicState.Z : state;
        }

        public void settle() {
            for (int pass = 0; pass < ChipLogicSimulator.MAX_PASSES; pass++) {
                LogicState[] next = evaluatePass();
                if (Arrays.equals(next, netState)) {
                    return;
                }
                System.arraycopy(next, 0, netState, 0, next.length);
            }
        }

        /** Drop volatile state. Outputs and internal nets go back to Z. */
        public void losePower() {
            Arrays.fill(netState, LogicState.Z);
        }

        /**
         * Start from a cleared netlist. A sequential circuit that does not resolve on its own
         * gets a fresh seed and settles to a valid state. The previous powered state is not kept.
         */
        public void powerUp(long seed) {
            losePower();
            settleUntilQuiet();
            if ((!chip.sequential && !outputsUnresolved()) || (stable() && quiescent() && !outputsUnresolved())) {
                return;
            }
            Random random = new Random(seed);
            for (int attempt = 0; attempt < 32; attempt++) {
                losePower();
                settleUntilQuiet();
                boolean preferOne = ((seed + attempt) & 1L) == 0L;
                boolean first = true;
                for (int net = 0; net < netState.length; net++) {
                    if (netState[net] == LogicState.Z || netState[net] == LogicState.X) {
                        boolean one = first ? preferOne : random.nextBoolean();
                        first = false;
                        netState[net] = one ? LogicState.ONE : LogicState.ZERO;
                    }
                }
                settleUntilQuiet();
                if (stable() && quiescent()) {
                    return;
                }
            }
        }

        private void settleUntilQuiet() {
            for (int i = 0; i < 8; i++) {
                settle();
                if (quiescent()) {
                    return;
                }
            }
        }

        private boolean quiescent() {
            return Arrays.equals(evaluatePass(), netState);
        }

        private boolean outputsUnresolved() {
            boolean sawOutput = false;
            for (int slot = 0; slot < chip.pinCount(); slot++) {
                if (PinType.byId(chip.pinType[slot] & 0xFF) != PinType.OUTPUT) {
                    continue;
                }
                sawOutput = true;
                LogicState state = packageState(chip.pinPackage[slot]);
                if (state != LogicState.ONE && state != LogicState.ZERO) {
                    return true;
                }
            }
            return !sawOutput && chip.sequential;
        }

        private boolean stable() {
            for (LogicState state : netState) {
                if (state == LogicState.X) {
                    return false;
                }
            }
            if (!chip.sequential) {
                return true;
            }
            boolean sawOutput = false;
            boolean driven = false;
            for (int slot = 0; slot < chip.pinCount(); slot++) {
                if (PinType.byId(chip.pinType[slot] & 0xFF) != PinType.OUTPUT) {
                    continue;
                }
                sawOutput = true;
                LogicState state = packageState(chip.pinPackage[slot]);
                if (state == LogicState.X) {
                    return false;
                }
                if (state == LogicState.ONE || state == LogicState.ZERO) {
                    driven = true;
                }
            }
            return !sawOutput || driven;
        }

        public LogicState packageState(int packagePin) {
            LogicState observed = LogicState.Z;
            boolean any = false;
            for (int slot = 0; slot < chip.pinCount(); slot++) {
                if (chip.pinPackage[slot] != packagePin) {
                    continue;
                }
                any = true;
                int net = chip.pinNet[slot];
                LogicState value = net < 0 || net >= netState.length ? LogicState.Z : netState[net];
                observed = any && observed != LogicState.Z ? LogicState.merge(observed, value) : value;
            }
            return any ? observed : LogicState.Z;
        }

        public LogicState netState(int net) {
            if (net < 0 || net >= netState.length) {
                return LogicState.Z;
            }
            return netState[net];
        }

        /**
         * Conflicted nets that are not already visible on an output pin.
         * Output conflicts heat through the package drivers; these are the rest.
         */
        public int internalConflictCount() {
            boolean[] outputNet = new boolean[Math.max(netState.length, 1)];
            for (int slot = 0; slot < chip.pinCount(); slot++) {
                if (PinType.byId(chip.pinType[slot] & 0xFF) != PinType.OUTPUT) {
                    continue;
                }
                int net = chip.pinNet[slot];
                if (net >= 0 && net < outputNet.length) {
                    outputNet[net] = true;
                }
            }
            int count = 0;
            for (int net = 0; net < netState.length; net++) {
                if (netState[net] == LogicState.X && !outputNet[net]) {
                    count++;
                }
            }
            return count;
        }

        private LogicState[] evaluatePass() {
            int nets = chip.netCount;
            LogicState[] drive = filled(Math.max(nets, 1), LogicState.Z);
            for (int slot = 0; slot < chip.pinCount(); slot++) {
                int net = chip.pinNet[slot];
                if (net < 0 || net >= nets) {
                    continue;
                }
                PinType type = PinType.byId(chip.pinType[slot] & 0xFF);
                LogicState value = switch (type) {
                    case CONSTANT_0 -> LogicState.ZERO;
                    case CONSTANT_1 -> LogicState.ONE;
                    case OUTPUT -> LogicState.Z;
                    case INPUT -> packageDrive[chip.pinPackage[slot]];
                };
                if (value != LogicState.Z) {
                    drive[net] = LogicState.merge(drive[net], value);
                }
            }

            LogicState[] next = filled(nets, LogicState.Z);
            System.arraycopy(drive, 0, next, 0, nets);
            for (int pass = 0; pass < Math.max(1, nets); pass++) {
                boolean changed = false;
                for (int t = 0; t < chip.transistorType.length; t++) {
                    if (chip.terminalA[t] < 0 || chip.terminalB[t] < 0 || chip.gateNet[t] < 0) {
                        continue;
                    }
                    changed |= passThrough(t, netState(chip.gateNet[t]), next);
                }
                if (!changed) {
                    break;
                }
            }
            return next;
        }

        private boolean passThrough(int transistor, LogicState gate, LogicState[] next) {
            boolean nmos = chip.transistorType[transistor] == 0;
            boolean unknown = gate == LogicState.X;
            boolean on = nmos
                    ? gate == LogicState.ONE || unknown
                    : gate == LogicState.ZERO || unknown;
            if (!on) {
                return false;
            }
            LogicState passed = nmos ? LogicState.ZERO : LogicState.ONE;
            if (unknown) {
                passed = LogicState.X;
            }
            boolean changed = false;
            changed |= accept(next, chip.terminalA[transistor], chip.terminalB[transistor], passed, unknown);
            changed |= accept(next, chip.terminalB[transistor], chip.terminalA[transistor], passed, unknown);
            return changed;
        }

        private static boolean accept(LogicState[] next, int from, int to, LogicState passed, boolean unknown) {
            LogicState source = next[from];
            if (!unknown && source != passed && source != LogicState.X) {
                return false;
            }
            LogicState incoming = unknown ? LogicState.X : source;
            if (incoming == LogicState.Z) {
                return false;
            }
            LogicState merged = LogicState.merge(next[to], incoming);
            if (merged == next[to]) {
                return false;
            }
            next[to] = merged;
            return true;
        }

        private static LogicState[] filled(int size, LogicState state) {
            LogicState[] values = new LogicState[size];
            Arrays.fill(values, state);
            return values;
        }
    }
}
