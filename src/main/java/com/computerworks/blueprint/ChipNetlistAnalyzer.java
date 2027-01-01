package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Extracts nets, MOSFETs, pins, and DRC from a {@link ChipLayout}.
 *
 * <p>Diffusion and transistor gates are 4-connected. Poly and each metal layer connect only
 * across explicit bridges. A metal-1 via joins metal to poly, gate, or diffusion in that cell.
 * A via on metal k joins it to metal k-1.
 */
public final class ChipNetlistAnalyzer {
    private static final int DIFF = 0;
    private static final int GATE = 1;
    private static final int POLY = 2;
    private static final int[] DX = {1, -1, 0, 0};
    private static final int[] DY = {0, 0, 1, -1};

    private ChipNetlistAnalyzer() {
    }

    public static ChipNetlist analyze(ChipLayout layout) {
        int metals = layout.metalLayers();
        int layerCount = 3 + metals;
        int nodeCount = layerCount * layout.cells();
        boolean[] active = new boolean[nodeCount];
        for (int y = 0; y < layout.size(); y++) {
            for (int x = 0; x < layout.size(); x++) {
                int cell = cell(layout, x, y);
                if (layout.diffusionConductor(x, y)) {
                    active[node(layout, DIFF, cell)] = true;
                }
                if (layout.gate(x, y)) {
                    active[node(layout, GATE, cell)] = true;
                }
                if (layout.poly(x, y)) {
                    active[node(layout, POLY, cell)] = true;
                }
                for (int layer = 0; layer < metals; layer++) {
                    if (layout.metal(layer, x, y)) {
                        active[node(layout, 3 + layer, cell)] = true;
                    }
                }
            }
        }

        UnionFind unionFind = new UnionFind(nodeCount);
        for (int y = 0; y < layout.size(); y++) {
            for (int x = 0; x < layout.size(); x++) {
                int cell = cell(layout, x, y);
                connectPlane(unionFind, active, layout, x, y, DIFF, true);
                connectPlane(unionFind, active, layout, x, y, GATE, true);
                connectPlane(unionFind, active, layout, x, y, POLY, false);
                for (int layer = 0; layer < metals; layer++) {
                    connectMetal(unionFind, active, layout, layer, x, y);
                }
                if (layout.poly(x, y) && layout.gate(x, y)) {
                    join(unionFind, active, node(layout, POLY, cell), node(layout, GATE, cell));
                }
                for (int dir = 0; dir < 4; dir++) {
                    int nx = x + DX[dir];
                    int ny = y + DY[dir];
                    if (layout.polyLinked(x, y, nx, ny) && layout.gate(nx, ny)) {
                        join(unionFind, active, node(layout, POLY, cell), node(layout, GATE, cell(layout, nx, ny)));
                    }
                }
                if (layout.via(0, x, y) && layout.metal(0, x, y)) {
                    if (layout.diffusionConductor(x, y)) {
                        join(unionFind, active, node(layout, DIFF, cell), node(layout, 3, cell));
                    }
                    if (layout.gate(x, y)) {
                        join(unionFind, active, node(layout, GATE, cell), node(layout, 3, cell));
                    }
                    if (layout.poly(x, y)) {
                        join(unionFind, active, node(layout, POLY, cell), node(layout, 3, cell));
                    }
                }
                for (int layer = 1; layer < metals; layer++) {
                    if (layout.via(layer, x, y) && layout.metal(layer, x, y) && layout.metal(layer - 1, x, y)) {
                        join(unionFind, active, node(layout, 3 + layer, cell), node(layout, 3 + layer - 1, cell));
                    }
                }
            }
        }

        int[] nets = new int[nodeCount];
        Arrays.fill(nets, -1);
        Map<Integer, Integer> ids = new HashMap<>();
        int nextId = 0;
        for (int node = 0; node < nodeCount; node++) {
            if (!active[node]) {
                continue;
            }
            int root = unionFind.find(node);
            Integer id = ids.get(root);
            if (id == null) {
                id = nextId++;
                ids.put(root, id);
            }
            nets[node] = id;
        }

        List<DrcWarning> warnings = new ArrayList<>();
        List<ConnectedPin> pins = new ArrayList<>();
        Set<Integer> pinNets = new HashSet<>();
        for (Pin pin : layout.pins()) {
            int attached = attachmentLayer(layout, pin.x(), pin.y());
            int netId = attached < 0 ? -1 : nets[node(layout, attached, cell(layout, pin.x(), pin.y()))];
            if (netId < 0) {
                warnings.add(new DrcWarning(DrcCode.PIN_DISCONNECTED, pin.x(), pin.y()));
            } else {
                pinNets.add(netId);
            }
            pins.add(new ConnectedPin(pin, netId));
        }

        List<Transistor> transistors = new ArrayList<>();
        for (int y = 0; y < layout.size(); y++) {
            for (int x = 0; x < layout.size(); x++) {
                if (!layout.channel(x, y)) {
                    continue;
                }
                Diffusion dopant = layout.diffusion(x, y);
                MosfetType type = dopant == Diffusion.N ? MosfetType.NMOS : MosfetType.PMOS;
                boolean left = terminal(layout, x - 1, y, dopant);
                boolean right = terminal(layout, x + 1, y, dopant);
                boolean up = terminal(layout, x, y - 1, dopant);
                boolean down = terminal(layout, x, y + 1, dopant);
                boolean horizontal = left && right;
                boolean vertical = up && down;
                int gateVertical = (gateAt(layout, x, y - 1) ? 1 : 0) + (gateAt(layout, x, y + 1) ? 1 : 0);
                int gateHorizontal = (gateAt(layout, x - 1, y) ? 1 : 0) + (gateAt(layout, x + 1, y) ? 1 : 0);

                ChannelAxis axis;
                if (horizontal && !vertical) {
                    axis = ChannelAxis.HORIZONTAL;
                } else if (vertical && !horizontal) {
                    axis = ChannelAxis.VERTICAL;
                } else if (horizontal) {
                    axis = ChannelAxis.HORIZONTAL;
                    if (gateVertical == gateHorizontal) {
                        warnings.add(new DrcWarning(DrcCode.AMBIGUOUS_CHANNEL, x, y));
                    } else if (gateHorizontal > gateVertical) {
                        axis = ChannelAxis.VERTICAL;
                    }
                } else {
                    axis = ChannelAxis.UNKNOWN;
                    warnings.add(new DrcWarning(DrcCode.MISSING_TERMINAL, x, y));
                }

                int terminalA = -1;
                int terminalB = -1;
                if (axis == ChannelAxis.HORIZONTAL) {
                    terminalA = net(layout, nets, DIFF, x - 1, y);
                    terminalB = net(layout, nets, DIFF, x + 1, y);
                } else if (axis == ChannelAxis.VERTICAL) {
                    terminalA = net(layout, nets, DIFF, x, y - 1);
                    terminalB = net(layout, nets, DIFF, x, y + 1);
                }
                if (axis != ChannelAxis.UNKNOWN && (terminalA < 0 || terminalB < 0)) {
                    warnings.add(new DrcWarning(DrcCode.MISSING_TERMINAL, x, y));
                }
                if (terminalA >= 0 && terminalA == terminalB) {
                    warnings.add(new DrcWarning(DrcCode.SHORTED_CHANNEL, x, y));
                }
                int gateNet = net(layout, nets, GATE, x, y);
                transistors.add(new Transistor(type, x, y, axis, terminalA, terminalB, gateNet));
            }
        }

        Set<Integer> drivenNets = new HashSet<>(pinNets);
        for (Transistor transistor : transistors) {
            if (transistor.terminalA() >= 0) {
                drivenNets.add(transistor.terminalA());
            }
            if (transistor.terminalB() >= 0) {
                drivenNets.add(transistor.terminalB());
            }
        }
        for (Transistor transistor : transistors) {
            int gateNet = transistor.gateNet();
            if (gateNet < 0 || !drivenNets.contains(gateNet)) {
                warnings.add(new DrcWarning(DrcCode.FLOATING_GATE, transistor.x(), transistor.y()));
            }
        }

        for (int y = 0; y < layout.size(); y++) {
            for (int x = 0; x < layout.size(); x++) {
                if (layout.poly(x, y) && layout.diffusion(x, y) != Diffusion.NONE) {
                    warnings.add(new DrcWarning(DrcCode.POLY_ON_DIFFUSION, x, y));
                }
                for (int layer = 0; layer < metals; layer++) {
                    if (metalEndMistake(layout, nets, layer, x, y)) {
                        warnings.add(new DrcWarning(DrcCode.METAL_TOUCHES, x, y));
                    }
                }
                if (layout.via(0, x, y) && layout.metal(0, x, y)
                        && !layout.diffusionConductor(x, y) && !layout.gate(x, y) && !layout.poly(x, y)) {
                    warnings.add(new DrcWarning(DrcCode.INEFFECTIVE_CONTACT, x, y));
                }
                for (int layer = 1; layer < metals; layer++) {
                    if (layout.via(layer, x, y) && !(layout.metal(layer, x, y) && layout.metal(layer - 1, x, y))) {
                        warnings.add(new DrcWarning(DrcCode.INEFFECTIVE_CONTACT, x, y));
                    }
                }
            }
        }

        flagSupplyShorts(layout, pins, warnings);
        warnings.sort(Comparator.comparingInt((DrcWarning warning) -> warning.code().ordinal())
                .thenComparingInt(DrcWarning::y)
                .thenComparingInt(DrcWarning::x));
        return new ChipNetlist(transistors, pins, warnings, nextId, metals, layout.size(), nets);
    }

    /**
     * A continuing metal trace may cross diffusion, a gate, or poly. Flag only a metal end
     * that stops on one of those features, or on the metal below, without already sharing
     * that net. A via elsewhere on the same metal net counts as joined.
     */
    private static boolean metalEndMistake(ChipLayout layout, int[] nets, int layer, int x, int y) {
        if (!layout.metal(layer, x, y) || layout.via(layer, x, y)) {
            return false;
        }
        int links = 0;
        if (layout.metalLinked(layer, x, y, x + 1, y)) {
            links++;
        }
        if (layout.metalLinked(layer, x, y, x - 1, y)) {
            links++;
        }
        if (layout.metalLinked(layer, x, y, x, y + 1)) {
            links++;
        }
        if (layout.metalLinked(layer, x, y, x, y - 1)) {
            links++;
        }
        if (links >= 2) {
            return false;
        }
        int metalNet = net(layout, nets, 3 + layer, x, y);
        boolean feature = false;
        boolean unjoined = false;
        if (layout.diffusion(x, y) != Diffusion.NONE) {
            feature = true;
            unjoined |= !joined(metalNet, net(layout, nets, DIFF, x, y));
        }
        if (layout.gate(x, y)) {
            feature = true;
            unjoined |= !joined(metalNet, net(layout, nets, GATE, x, y));
        }
        if (layout.poly(x, y)) {
            feature = true;
            unjoined |= !joined(metalNet, net(layout, nets, POLY, x, y));
        }
        if (layer > 0 && layout.metal(layer - 1, x, y)) {
            feature = true;
            unjoined |= !joined(metalNet, net(layout, nets, 3 + layer - 1, x, y));
        }
        return feature && unjoined;
    }

    private static boolean joined(int metalNet, int featureNet) {
        return metalNet >= 0 && featureNet >= 0 && metalNet == featureNet;
    }

    private static void flagSupplyShorts(ChipLayout layout, List<ConnectedPin> pins, List<DrcWarning> warnings) {
        int oneNet = -1;
        int zeroNet = -1;
        Pin onePin = null;
        Pin zeroPin = null;
        for (ConnectedPin connected : pins) {
            if (connected.netId() < 0) {
                continue;
            }
            if (connected.pin().type() == PinType.CONSTANT_1 && onePin == null) {
                oneNet = connected.netId();
                onePin = connected.pin();
            } else if (connected.pin().type() == PinType.CONSTANT_0 && zeroPin == null) {
                zeroNet = connected.netId();
                zeroPin = connected.pin();
            }
        }
        // A later constant can still share the other supply's net.
        for (ConnectedPin connected : pins) {
            if (connected.netId() < 0) {
                continue;
            }
            if (connected.pin().type() == PinType.CONSTANT_1 && zeroNet >= 0 && connected.netId() == zeroNet) {
                oneNet = connected.netId();
                onePin = connected.pin();
            }
            if (connected.pin().type() == PinType.CONSTANT_0 && oneNet >= 0 && connected.netId() == oneNet) {
                zeroNet = connected.netId();
                zeroPin = connected.pin();
            }
        }
        if (onePin != null && zeroPin != null && oneNet >= 0 && oneNet == zeroNet) {
            warnings.add(new DrcWarning(DrcCode.SUPPLY_SHORT, onePin.x(), onePin.y()));
        }
        for (ConnectedPin connected : pins) {
            if (connected.pin().type() != PinType.INPUT || connected.netId() < 0) {
                continue;
            }
            if (connected.netId() == oneNet || connected.netId() == zeroNet) {
                warnings.add(new DrcWarning(DrcCode.INPUT_SUPPLY_SHORT, connected.pin().x(), connected.pin().y()));
            }
        }
    }

    private static void connectPlane(UnionFind unionFind, boolean[] active, ChipLayout layout, int x, int y, int layer, boolean fourConnected) {
        int here = node(layout, layer, cell(layout, x, y));
        if (!active[here]) {
            return;
        }
        for (int dir = 0; dir < 4; dir++) {
            int nx = x + DX[dir];
            int ny = y + DY[dir];
            if (!layout.inBounds(nx, ny)) {
                continue;
            }
            int there = node(layout, layer, cell(layout, nx, ny));
            if (!active[there]) {
                continue;
            }
            if (layer == DIFF && layout.diffusion(x, y) != layout.diffusion(nx, ny)) {
                continue;
            }
            if (!fourConnected && !layout.polyLinked(x, y, nx, ny)) {
                continue;
            }
            unionFind.union(here, there);
        }
    }

    private static void connectMetal(UnionFind unionFind, boolean[] active, ChipLayout layout, int layer, int x, int y) {
        int here = node(layout, 3 + layer, cell(layout, x, y));
        if (!active[here]) {
            return;
        }
        for (int dir = 0; dir < 4; dir++) {
            int nx = x + DX[dir];
            int ny = y + DY[dir];
            if (!layout.inBounds(nx, ny) || !layout.metalLinked(layer, x, y, nx, ny)) {
                continue;
            }
            int there = node(layout, 3 + layer, cell(layout, nx, ny));
            if (active[there]) {
                unionFind.union(here, there);
            }
        }
    }

    private static void join(UnionFind unionFind, boolean[] active, int a, int b) {
        if (active[a] && active[b]) {
            unionFind.union(a, b);
        }
    }

    private static int attachmentLayer(ChipLayout layout, int x, int y) {
        for (int layer = layout.metalLayers() - 1; layer >= 0; layer--) {
            if (layout.metal(layer, x, y)) {
                return 3 + layer;
            }
        }
        if (layout.poly(x, y)) {
            return POLY;
        }
        if (layout.diffusionConductor(x, y)) {
            return DIFF;
        }
        if (layout.gate(x, y)) {
            return GATE;
        }
        return -1;
    }

    private static boolean terminal(ChipLayout layout, int x, int y, Diffusion type) {
        return layout.inBounds(x, y) && layout.diffusionConductor(x, y) && layout.diffusion(x, y) == type;
    }

    private static boolean gateAt(ChipLayout layout, int x, int y) {
        return layout.inBounds(x, y) && layout.gate(x, y);
    }

    private static int cell(ChipLayout layout, int x, int y) {
        return x + y * layout.size();
    }

    private static int node(ChipLayout layout, int layer, int cell) {
        return layer * layout.cells() + cell;
    }

    private static int net(ChipLayout layout, int[] nets, int layer, int x, int y) {
        if (!layout.inBounds(x, y)) {
            return -1;
        }
        return nets[node(layout, layer, cell(layout, x, y))];
    }

    private static final class UnionFind {
        private final int[] parent;
        private final int[] rank;

        private UnionFind(int size) {
            parent = new int[size];
            rank = new int[size];
            for (int i = 0; i < size; i++) {
                parent[i] = i;
            }
        }

        private int find(int value) {
            int root = value;
            while (parent[root] != root) {
                root = parent[root];
            }
            while (parent[value] != root) {
                int next = parent[value];
                parent[value] = root;
                value = next;
            }
            return root;
        }

        private void union(int a, int b) {
            int rootA = find(a);
            int rootB = find(b);
            if (rootA == rootB) {
                return;
            }
            if (rank[rootA] < rank[rootB]) {
                parent[rootA] = rootB;
            } else if (rank[rootA] > rank[rootB]) {
                parent[rootB] = rootA;
            } else {
                parent[rootB] = rootA;
                rank[rootA]++;
            }
        }
    }
}
