package com.computerworks.breadboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Electrical groups formed by breadboard strips, rails, and jumpers.
 * Chip pins are recorded on the net they sit in, but they do not join nets yet.
 * A later sub-tick simulation can read {@link #nets(BreadboardState)}.
 */
public final class BreadboardNetlist {
    private BreadboardNetlist() {
    }

    public record PinAttach(int chipIndex, int packagePin, int hole) {
    }

    public record Net(int id, int[] holes, List<PinAttach> pins) {
    }

    public static int[] connected(BreadboardState state, int hole) {
        if (!BreadboardSpec.validHole(hole)) {
            return new int[0];
        }
        int[] parent = parents(state);
        int root = find(parent, hole);
        int count = 0;
        for (int i = 0; i < BreadboardSpec.HOLE_COUNT; i++) {
            if (find(parent, i) == root) {
                count++;
            }
        }
        int[] holes = new int[count];
        int n = 0;
        for (int i = 0; i < BreadboardSpec.HOLE_COUNT; i++) {
            if (find(parent, i) == root) {
                holes[n++] = i;
            }
        }
        return holes;
    }

    public static boolean connected(BreadboardState state, int a, int b) {
        if (!BreadboardSpec.validHole(a) || !BreadboardSpec.validHole(b)) {
            return false;
        }
        int[] parent = parents(state);
        return find(parent, a) == find(parent, b);
    }

    public static List<Net> nets(BreadboardState state) {
        int[] parent = parents(state);
        int[] netOfRoot = new int[BreadboardSpec.HOLE_COUNT];
        Arrays.fill(netOfRoot, -1);
        List<List<Integer>> groups = new ArrayList<>();
        for (int hole = 0; hole < BreadboardSpec.HOLE_COUNT; hole++) {
            int root = find(parent, hole);
            if (netOfRoot[root] < 0) {
                netOfRoot[root] = groups.size();
                groups.add(new ArrayList<>());
            }
            groups.get(netOfRoot[root]).add(hole);
        }
        List<Net> nets = new ArrayList<>();
        for (int id = 0; id < groups.size(); id++) {
            List<Integer> holes = groups.get(id);
            int[] packed = new int[holes.size()];
            for (int i = 0; i < holes.size(); i++) {
                packed[i] = holes.get(i);
            }
            List<PinAttach> pins = new ArrayList<>();
            for (int chipIndex = 0; chipIndex < state.chips().size(); chipIndex++) {
                PlacedChip chip = state.chips().get(chipIndex);
                int[] chipHoles = BreadboardSpec.chipHoles(chip.anchorCol(), chip.packagePins());
                if (chipHoles == null) {
                    continue;
                }
                for (int pin = 0; pin < chipHoles.length; pin++) {
                    if (netOfRoot[find(parent, chipHoles[pin])] == id) {
                        pins.add(new PinAttach(chipIndex, pin + 1, chipHoles[pin]));
                    }
                }
            }
            nets.add(new Net(id, packed, List.copyOf(pins)));
        }
        return List.copyOf(nets);
    }

    private static int[] parents(BreadboardState state) {
        int[] parent = new int[BreadboardSpec.HOLE_COUNT];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        int[] stripHead = new int[BreadboardSpec.COLS * 2 + BreadboardSpec.RAIL_COUNT];
        Arrays.fill(stripHead, -1);
        for (int hole = 0; hole < BreadboardSpec.HOLE_COUNT; hole++) {
            int strip = BreadboardSpec.stripId(hole);
            if (stripHead[strip] < 0) {
                stripHead[strip] = hole;
            } else {
                union(parent, stripHead[strip], hole);
            }
        }
        for (BreadboardJumper jumper : state.jumpers()) {
            union(parent, jumper.from(), jumper.to());
        }
        for (PlacedPart part : state.parts()) {
            for (int[] link : part.links()) {
                union(parent, link[0], link[1]);
            }
        }
        return parent;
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
}
