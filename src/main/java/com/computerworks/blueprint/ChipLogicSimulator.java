package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Switch-level four-state evaluator.
 *
 * <p>An on NMOS passes only {@code 0}. An on PMOS passes only {@code 1}. A blocked value
 * leaves the far side at {@code Z} unless something else drives it. Each {@link #step()}
 * runs at most {@link #MAX_PASSES} passes and keeps the state for the next step.
 */
public final class ChipLogicSimulator {
    public static final int MAX_PASSES = 64;

    private ChipLayout layout = ChipLayout.empty();
    private ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
    private LogicState[] netState = new LogicState[0];
    private String[] blockNote = new String[0];
    private final Map<Long, LogicState> drives = new HashMap<>();

    public void load(ChipLayout layout) {
        this.layout = layout.copy();
        this.netlist = ChipNetlistAnalyzer.analyze(this.layout);
        this.netState = filled(netlist.netCount(), LogicState.Z);
        this.blockNote = new String[netlist.netCount()];
        drives.keySet().removeIf(key -> this.layout.pin(unpackX(key), unpackY(key)) == null);
        settle();
        powerUp(System.nanoTime());
    }

    /**
     * Feedback loops that stay at Z or X after a normal settle get a random 0 or 1,
     * then settle again. Nodes that are not in a loop stay Z.
     */
    public void powerUp(long seed) {
        netState = filled(netlist.netCount(), LogicState.Z);
        settleQuiet();
        boolean[] loop = loopNets();
        if (settleQuiet() && !unresolvedLoop(loop)) {
            return;
        }
        Random random = new Random(seed);
        for (int attempt = 0; attempt < 32; attempt++) {
            netState = filled(netlist.netCount(), LogicState.Z);
            settle();
            if (!unresolvedLoop(loop)) {
                return;
            }
            boolean preferOne = ((seed + attempt) & 1L) == 0L;
            boolean first = true;
            for (int net = 0; net < netState.length; net++) {
                if (netState[net] == LogicState.Z || netState[net] == LogicState.X) {
                    boolean one = first ? preferOne : random.nextBoolean();
                    first = false;
                    netState[net] = one ? LogicState.ONE : LogicState.ZERO;
                }
            }
            if (settleQuiet() && !unresolvedLoop(loop)) {
                return;
            }
        }
    }

    private boolean settleQuiet() {
        for (int i = 0; i < 8; i++) {
            if (step()) {
                return true;
            }
        }
        return false;
    }

    private boolean unresolvedLoop(boolean[] loop) {
        for (int net = 0; net < netState.length; net++) {
            if (loop[net] && (netState[net] == LogicState.Z || netState[net] == LogicState.X)) {
                return true;
            }
        }
        return false;
    }

    private boolean[] loopNets() {
        int nets = netlist.netCount();
        List<List<Integer>> edges = new ArrayList<>();
        for (int i = 0; i < nets; i++) {
            edges.add(new ArrayList<>());
        }
        for (Transistor transistor : netlist.transistors()) {
            int gate = transistor.gateNet();
            if (gate < 0 || gate >= nets) {
                continue;
            }
            if (transistor.terminalA() >= 0 && transistor.terminalA() < nets) {
                edges.get(gate).add(transistor.terminalA());
            }
            if (transistor.terminalB() >= 0 && transistor.terminalB() < nets) {
                edges.get(gate).add(transistor.terminalB());
            }
        }
        boolean[] loop = new boolean[nets];
        for (int start = 0; start < nets; start++) {
            if (reaches(start, start, edges, new boolean[nets], true)) {
                loop[start] = true;
            }
        }
        return loop;
    }

    private static boolean reaches(int start, int node, List<List<Integer>> edges, boolean[] seen, boolean first) {
        if (!first && node == start) {
            return true;
        }
        if (!first && seen[node]) {
            return false;
        }
        seen[node] = true;
        for (int next : edges.get(node)) {
            if (next == start || reaches(start, next, edges, seen, false)) {
                return true;
            }
        }
        return false;
    }

    public ChipLayout layout() {
        return layout.copy();
    }

    public ChipNetlist netlist() {
        return netlist;
    }

    public LogicState driveAt(int x, int y) {
        Pin pin = layout.pin(x, y);
        if (pin != null && pin.type() == PinType.CONSTANT_0) {
            return LogicState.ZERO;
        }
        if (pin != null && pin.type() == PinType.CONSTANT_1) {
            return LogicState.ONE;
        }
        return drives.getOrDefault(pack(x, y), LogicState.Z);
    }

    public LogicState cyclePin(int x, int y) {
        Pin pin = layout.pin(x, y);
        if (pin == null || pin.type() != PinType.INPUT) {
            return driveAt(x, y);
        }
        LogicState next = drives.getOrDefault(pack(x, y), LogicState.Z).nextDrive();
        if (next == LogicState.Z) {
            drives.remove(pack(x, y));
        } else {
            drives.put(pack(x, y), next);
        }
        settle();
        return next;
    }

    public void setDrive(int x, int y, LogicState state) {
        if (layout.pin(x, y) == null) {
            return;
        }
        if (state == null || state == LogicState.Z) {
            drives.remove(pack(x, y));
        } else {
            drives.put(pack(x, y), state);
        }
    }

    public boolean step() {
        for (int pass = 0; pass < MAX_PASSES; pass++) {
            LogicState[] next = evaluatePass();
            if (Arrays.equals(next, netState)) {
                netState = next;
                refreshNotes();
                return true;
            }
            netState = next;
        }
        refreshNotes();
        return false;
    }

    public void settle() {
        step();
    }

    public LogicState netState(int netId) {
        if (netId < 0 || netId >= netState.length) {
            return LogicState.Z;
        }
        return netState[netId];
    }

    public String noteAt(int x, int y) {
        int net = visibleNet(x, y);
        if (net < 0 || net >= blockNote.length) {
            return null;
        }
        return blockNote[net];
    }

    public LogicState stateAt(int x, int y) {
        int net = visibleNet(x, y);
        if (net >= 0) {
            return netState(net);
        }
        if (layout.pin(x, y) != null) {
            return driveAt(x, y);
        }
        return LogicState.Z;
    }

    public LogicState pinState(String name) {
        for (ConnectedPin pin : netlist.pins()) {
            if (pin.pin().name().equals(name)) {
                if (pin.pin().type() == PinType.OUTPUT || driveAt(pin.pin().x(), pin.pin().y()) == LogicState.Z) {
                    return netState(pin.netId());
                }
                LogicState driven = driveAt(pin.pin().x(), pin.pin().y());
                LogicState net = netState(pin.netId());
                return net == LogicState.X ? LogicState.X : driven;
            }
        }
        throw new IllegalArgumentException("missing pin " + name);
    }

    private int visibleNet(int x, int y) {
        if (!layout.inBounds(x, y)) {
            return -1;
        }
        for (int layer = layout.metalLayers() - 1; layer >= 0; layer--) {
            if (layout.metal(layer, x, y)) {
                return netlist.netAtMetal(layer, x, y);
            }
        }
        if (layout.poly(x, y)) {
            return netlist.netAt(ConductorLayer.POLY, x, y);
        }
        if (layout.gate(x, y)) {
            return netlist.netAt(ConductorLayer.GATE, x, y);
        }
        if (layout.diffusionConductor(x, y)) {
            return netlist.netAt(ConductorLayer.DIFFUSION, x, y);
        }
        if (layout.channel(x, y)) {
            return netlist.netAt(ConductorLayer.GATE, x, y);
        }
        return -1;
    }

    private LogicState[] evaluatePass() {
        int nets = netlist.netCount();
        LogicState[] drive = filled(Math.max(nets, 1), LogicState.Z);
        for (ConnectedPin pin : netlist.pins()) {
            if (pin.netId() < 0) {
                continue;
            }
            LogicState value = driveAt(pin.pin().x(), pin.pin().y());
            if (pin.pin().type() == PinType.OUTPUT) {
                continue;
            }
            if (value != LogicState.Z) {
                drive[pin.netId()] = LogicState.merge(drive[pin.netId()], value);
            }
        }

        LogicState[] next = filled(nets, LogicState.Z);
        for (int net = 0; net < nets; net++) {
            next[net] = drive[net];
        }
        for (int pass = 0; pass < Math.max(1, nets); pass++) {
            boolean changed = false;
            for (Transistor transistor : netlist.transistors()) {
                if (transistor.terminalA() < 0 || transistor.terminalB() < 0 || transistor.gateNet() < 0) {
                    continue;
                }
                LogicState gate = netState(transistor.gateNet());
                changed |= passThrough(transistor, gate, next);
            }
            if (!changed) {
                break;
            }
        }
        return next;
    }

    private boolean passThrough(Transistor transistor, LogicState gate, LogicState[] next) {
        boolean unknown = gate == LogicState.X;
        boolean on = switch (transistor.type()) {
            case NMOS -> gate == LogicState.ONE || unknown;
            case PMOS -> gate == LogicState.ZERO || unknown;
        };
        if (!on) {
            return false;
        }
        LogicState passed = transistor.type() == MosfetType.NMOS ? LogicState.ZERO : LogicState.ONE;
        if (unknown) {
            passed = LogicState.X;
        }
        boolean changed = false;
        changed |= accept(next, transistor.terminalA(), transistor.terminalB(), passed, unknown);
        changed |= accept(next, transistor.terminalB(), transistor.terminalA(), passed, unknown);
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

    private void refreshNotes() {
        blockNote = new String[netlist.netCount()];
        for (Transistor transistor : netlist.transistors()) {
            if (transistor.terminalA() < 0 || transistor.terminalB() < 0 || transistor.gateNet() < 0) {
                continue;
            }
            LogicState gate = netState(transistor.gateNet());
            boolean on = transistor.type() == MosfetType.NMOS ? gate == LogicState.ONE : gate == LogicState.ZERO;
            if (!on) {
                continue;
            }
            noteBlocked(transistor, transistor.terminalA(), transistor.terminalB());
            noteBlocked(transistor, transistor.terminalB(), transistor.terminalA());
        }
    }

    private void noteBlocked(Transistor transistor, int from, int to) {
        LogicState source = netState(from);
        LogicState dest = netState(to);
        if (dest != LogicState.Z) {
            return;
        }
        if (transistor.type() == MosfetType.NMOS && source == LogicState.ONE) {
            blockNote[to] = BlueprintMessages.NMOS_BLOCKS_ONE;
        } else if (transistor.type() == MosfetType.PMOS && source == LogicState.ZERO) {
            blockNote[to] = BlueprintMessages.PMOS_BLOCKS_ZERO;
        }
    }

    private static LogicState[] filled(int size, LogicState state) {
        LogicState[] values = new LogicState[size];
        Arrays.fill(values, state);
        return values;
    }

    private static long pack(int x, int y) {
        return ((long) x << 32) | (y & 0xFFFFFFFFL);
    }

    private static int unpackX(long key) {
        return (int) (key >> 32);
    }

    private static int unpackY(long key) {
        return (int) key;
    }
}
