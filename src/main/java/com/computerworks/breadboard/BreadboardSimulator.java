package com.computerworks.breadboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.blueprint.CompiledChip;
import com.computerworks.blueprint.DipPackage;
import com.computerworks.blueprint.LogicState;
import com.computerworks.blueprint.PinType;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModDataComponents;

/**
 * One simulation domain per group of boards joined by cross-board jumpers.
 * Each game tick runs several switch-level passes. Rails are a local 5 V / 0 V supply
 * until a Power Grid feed exists.
 */
public final class BreadboardSimulator {
    private static final int SUBSTEPS = 4;
    private static final Map<Long, ChipRuntime> RUNTIMES = new HashMap<>();

    private BreadboardSimulator() {
    }

    public static void step(BreadboardBlockEntity board) {
        int count = board.boardCount();
        if (count == 0) {
            return;
        }
        int[] parent = new int[count];
        for (int i = 0; i < count; i++) {
            parent[i] = i;
        }
        for (CrossJumper link : board.links()) {
            union(parent, link.boardA(), link.boardB());
        }
        boolean[] started = new boolean[count];
        for (int i = 0; i < count; i++) {
            int root = find(parent, i);
            if (started[root]) {
                continue;
            }
            started[root] = true;
            List<Integer> domain = new ArrayList<>();
            for (int b = 0; b < count; b++) {
                if (find(parent, b) == root) {
                    domain.add(b);
                }
            }
            simulate(board, domain);
        }
    }

    private static void simulate(BreadboardBlockEntity board, List<Integer> domain) {
        int holes = BreadboardSpec.HOLE_COUNT;
        int[] parent = new int[domain.size() * holes];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        Map<Integer, Integer> slot = new HashMap<>();
        for (int i = 0; i < domain.size(); i++) {
            slot.put(domain.get(i), i);
            BreadboardState state = board.state(domain.get(i));
            joinBoard(parent, i * holes, state);
        }
        for (CrossJumper link : board.links()) {
            Integer a = slot.get(link.boardA());
            Integer b = slot.get(link.boardB());
            if (a != null && b != null) {
                union(parent, a * holes + link.holeA(), b * holes + link.holeB());
            }
        }

        LogicState[] net = new LogicState[parent.length];
        Arrays.fill(net, LogicState.Z);
        for (int i = 0; i < domain.size(); i++) {
            BreadboardState state = board.state(domain.get(i));
            for (int hole = 0; hole < holes; hole++) {
                if (!BreadboardSpec.terminal(hole)) {
                    int rail = BreadboardSpec.rail(hole);
                    LogicState supply = rail == BreadboardSpec.RAIL_TOP_PLUS || rail == BreadboardSpec.RAIL_BOTTOM_PLUS
                            ? LogicState.ONE
                            : LogicState.ZERO;
                    int root = find(parent, i * holes + hole);
                    net[root] = LogicState.merge(net[root], supply);
                }
            }
        }

        for (int sub = 0; sub < SUBSTEPS; sub++) {
            for (int i = 0; i < domain.size(); i++) {
                int boardIndex = domain.get(i);
                BreadboardState state = board.state(boardIndex);
                for (int chipIndex = 0; chipIndex < state.chips().size(); chipIndex++) {
                    PlacedChip chip = state.chips().get(chipIndex);
                    evaluateChip(board, boardIndex, chipIndex, chip, parent, net, i * holes);
                }
            }
        }
    }

    private static void evaluateChip(
            BreadboardBlockEntity board,
            int boardIndex,
            int chipIndex,
            PlacedChip placed,
            int[] parent,
            LogicState[] net,
            int base
    ) {
        CompiledChipComponent data = placed.stack().get(ModDataComponents.COMPILED_CHIP.get());
        if (data == null) {
            return;
        }
        CompiledChip chip = data.chip();
        long key = board.getBlockPos().asLong() * 31 + boardIndex * 17L + chipIndex;
        ChipRuntime runtime = RUNTIMES.get(key);
        if (runtime == null || runtime.chip != chip) {
            runtime = new ChipRuntime(chip, chip.runtime());
            RUNTIMES.put(key, runtime);
        }
        int[] holes = placed.holes();
        if (holes == null) {
            return;
        }
        int pins = chip.packagePins();
        LogicState vcc = pinNet(parent, net, base, holes, DipPackage.vccPin(pins));
        LogicState gnd = pinNet(parent, net, base, holes, DipPackage.gndPin(pins));
        boolean powered = vcc == LogicState.ONE && gnd == LogicState.ZERO;
        if (!powered) {
            if (runtime.powered) {
                runtime.logic.losePower();
                runtime.powered = false;
            }
            return;
        }
        for (int pin = 1; pin <= pins; pin++) {
            if (DipPackage.isSupplyPin(pins, pin)) {
                continue;
            }
            runtime.logic.drivePackage(pin, pinNet(parent, net, base, holes, pin));
        }
        if (!runtime.powered) {
            runtime.logic.powerUp(key ^ System.nanoTime());
            runtime.powered = true;
        } else {
            runtime.logic.settle();
        }
        for (int slot = 0; slot < chip.pinCount(); slot++) {
            if (chip.pinType(slot) != PinType.OUTPUT) {
                continue;
            }
            int packagePin = chip.packagePin(slot);
            if (packagePin < 1 || packagePin > holes.length) {
                continue;
            }
            LogicState driven = runtime.logic.packageState(packagePin);
            int root = find(parent, base + holes[packagePin - 1]);
            net[root] = LogicState.merge(net[root], driven);
        }
    }

    private static LogicState pinNet(int[] parent, LogicState[] net, int base, int[] holes, int packagePin) {
        if (packagePin < 1 || packagePin > holes.length) {
            return LogicState.Z;
        }
        return net[find(parent, base + holes[packagePin - 1])];
    }

    private static void joinBoard(int[] parent, int base, BreadboardState state) {
        int[] stripHead = new int[BreadboardSpec.COLS * 2 + BreadboardSpec.RAIL_COUNT];
        Arrays.fill(stripHead, -1);
        for (int hole = 0; hole < BreadboardSpec.HOLE_COUNT; hole++) {
            int strip = BreadboardSpec.stripId(hole);
            if (stripHead[strip] < 0) {
                stripHead[strip] = hole;
            } else {
                union(parent, base + stripHead[strip], base + hole);
            }
        }
        for (BreadboardJumper jumper : state.jumpers()) {
            union(parent, base + jumper.from(), base + jumper.to());
        }
        for (PlacedPart part : state.parts()) {
            for (int[] link : part.links()) {
                union(parent, base + link[0], base + link[1]);
            }
        }
    }

    private static int find(int[] parent, int hole) {
        int root = hole;
        while (parent[root] != root) {
            root = parent[root];
        }
        while (parent[hole] != root) {
            int next = parent[hole];
            parent[hole] = root;
            hole = next;
        }
        return root;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a);
        int rb = find(parent, b);
        if (ra != rb) {
            parent[rb] = ra;
        }
    }

    private static final class ChipRuntime {
        private final CompiledChip chip;
        private final CompiledChip.Runtime logic;
        private boolean powered;

        private ChipRuntime(CompiledChip chip, CompiledChip.Runtime logic) {
            this.chip = chip;
            this.logic = logic;
        }
    }
}
