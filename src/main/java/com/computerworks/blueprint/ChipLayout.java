package com.computerworks.blueprint;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

/**
 * Mutable square hard-chip canvas. The default die is 32×32; presets are 8, 16, 32, 64, and 128.
 *
 * <p>Stack, bottom to top: diffusion and transistor gates, routed polysilicon, then metal 1..N.
 * Poly and each metal layer use explicit edge bridges. A via on metal {@code k} joins that
 * layer to the layer below: metal 1 reaches poly, gate, and diffusion; metal k reaches metal k-1.
 */
public final class ChipLayout {
    public static final int SIZE = 32;
    public static final int CELLS = SIZE * SIZE;
    public static final int MAX_SIZE = 128;
    public static final int[] DIE_SIZES = {8, 16, 32, 64, 128};
    public static final int MAX_METAL_LAYERS = 8;
    static final int MAGIC_V6 = 0x43574C36;
    static final int MAGIC_V7 = 0x43574C37;
    static final int MAGIC_V8 = 0x43574C38;
    static final int MAGIC_V1 = 0x43574C31;
    static final int MAGIC_V2 = 0x43574C32;
    static final int MAGIC_V3 = 0x43574C33;
    static final int MAGIC = 0x43574C34;
    static final int MAGIC_V5 = 0x43574C35;

    public static final int BIT_GATE = 1;
    public static final int BIT_METAL = 1 << 1;
    public static final int BIT_METAL2 = 1 << 2;
    public static final int BIT_CONTACT_DIFF = 1 << 3;
    public static final int BIT_CONTACT_GATE = 1 << 4;
    public static final int BIT_VIA = 1 << 5;
    public static final int BIT_POLY = 1 << 6;
    private static final int V2_BITS = BIT_GATE | BIT_METAL | BIT_CONTACT_DIFF | BIT_CONTACT_GATE | BIT_VIA;
    private static final int LEGACY_BITS = V2_BITS | BIT_METAL2;

    public static final int EDGE_EAST = 1;
    public static final int EDGE_SOUTH = 1 << 1;
    public static final int EDGE_WEST = 1 << 2;
    public static final int EDGE_NORTH = 1 << 3;
    private static final int KNOWN_EDGES = EDGE_EAST | EDGE_SOUTH | EDGE_WEST | EDGE_NORTH;

    private final int size;
    private final int cells;
    private final byte[] diffusion;
    private final byte[] flags;
    private final byte[] polyEdges;
    private final byte[] viaMask;
    private final byte[][] metal;
    private final byte[][] metalEdges;
    private final Pin[] pins;
    private final PinMarker[] markers;
    private int metalLayers = 1;
    private TruthTable truthTable = TruthTable.empty();
    private DipPinMap dipPinMap = DipPinMap.empty();
    /** 0 means the smallest package that fits. */
    private int packagePins;
    private LidMarkings markings = LidMarkings.empty();

    public ChipLayout() {
        this(SIZE);
    }

    public ChipLayout(int size) {
        if (!validSize(size)) {
            throw new IllegalArgumentException("bad die size " + size);
        }
        this.size = size;
        this.cells = size * size;
        this.diffusion = new byte[cells];
        this.flags = new byte[cells];
        this.polyEdges = new byte[cells];
        this.viaMask = new byte[cells];
        this.metal = new byte[MAX_METAL_LAYERS][cells];
        this.metalEdges = new byte[MAX_METAL_LAYERS][cells];
        this.pins = new Pin[cells];
        this.markers = new PinMarker[cells];
    }

    public static ChipLayout empty() {
        return new ChipLayout();
    }

    public static ChipLayout empty(int size) {
        return new ChipLayout(size);
    }

    public static boolean validSize(int size) {
        for (int preset : DIE_SIZES) {
            if (preset == size) {
                return true;
            }
        }
        return false;
    }

    public int size() {
        return size;
    }

    public int cells() {
        return cells;
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < size && y < size;
    }

    public boolean isBorder(int x, int y) {
        return inBounds(x, y) && (x == 0 || y == 0 || x == size - 1 || y == size - 1);
    }

    public int metalLayers() {
        return metalLayers;
    }

    public void setMetalLayers(int count) {
        if (count < 1 || count > MAX_METAL_LAYERS) {
            throw new IllegalArgumentException("metal layer count " + count);
        }
        if (count < metalLayers) {
            for (int layer = count; layer < metalLayers; layer++) {
                Arrays.fill(metal[layer], (byte) 0);
                Arrays.fill(metalEdges[layer], (byte) 0);
                for (int i = 0; i < cells; i++) {
                    viaMask[i] = (byte) (viaMask[i] & ~(1 << layer));
                }
            }
        }
        metalLayers = count;
    }

    public boolean metalLayerEmpty(int layer) {
        checkLayer(layer);
        for (int i = 0; i < cells; i++) {
            if (metal[layer][i] != 0 || (viaMask[i] & (1 << layer)) != 0) {
                return false;
            }
        }
        return true;
    }

    public ChipLayout copy() {
        ChipLayout copy = new ChipLayout(size);
        System.arraycopy(diffusion, 0, copy.diffusion, 0, cells);
        System.arraycopy(flags, 0, copy.flags, 0, cells);
        System.arraycopy(polyEdges, 0, copy.polyEdges, 0, cells);
        System.arraycopy(viaMask, 0, copy.viaMask, 0, cells);
        for (int layer = 0; layer < MAX_METAL_LAYERS; layer++) {
            System.arraycopy(metal[layer], 0, copy.metal[layer], 0, cells);
            System.arraycopy(metalEdges[layer], 0, copy.metalEdges[layer], 0, cells);
        }
        System.arraycopy(pins, 0, copy.pins, 0, cells);
        System.arraycopy(markers, 0, copy.markers, 0, cells);
        copy.metalLayers = metalLayers;
        copy.truthTable = truthTable.copy();
        copy.dipPinMap = dipPinMap;
        copy.packagePins = packagePins;
        copy.markings = markings;
        return copy;
    }

    /** True when shrinking would drop drawn cells or a pin that cannot move to the new border. */
    public boolean resizeWouldCut(int newSize) {
        if (!validSize(newSize)) {
            throw new IllegalArgumentException("bad die size " + newSize);
        }
        if (newSize >= size) {
            return pinCollision(newSize);
        }
        boolean[] claimed = new boolean[newSize * newSize];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                Pin pin = pin(x, y);
                boolean outside = x >= newSize || y >= newSize;
                if (pin == null) {
                    if (outside && (hasDrawing(x, y) || marker(x, y) != null)) {
                        return true;
                    }
                    continue;
                }
                int[] moved = movedPin(pin, newSize);
                if (moved == null) {
                    return true;
                }
                if (outside && hasDrawing(x, y)) {
                    return true;
                }
                int slot = moved[0] + moved[1] * newSize;
                if (claimed[slot]) {
                    return true;
                }
                claimed[slot] = true;
            }
        }
        return false;
    }

    private boolean pinCollision(int newSize) {
        boolean[] claimed = new boolean[newSize * newSize];
        for (Pin pin : pins()) {
            int[] moved = movedPin(pin, newSize);
            if (moved == null) {
                return true;
            }
            int slot = moved[0] + moved[1] * newSize;
            if (claimed[slot]) {
                return true;
            }
            claimed[slot] = true;
        }
        return false;
    }

    private boolean hasDrawing(int x, int y) {
        int i = index(x, y);
        if (diffusion[i] != 0 || flags[i] != 0 || polyEdges[i] != 0 || viaMask[i] != 0) {
            return true;
        }
        for (int layer = 0; layer < metalLayers; layer++) {
            if (metal[layer][i] != 0 || metalEdges[layer][i] != 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Content stays anchored at the top-left. Pins on the right or bottom border move to the
     * matching new border. {@code discard} drops anything that no longer fits.
     */
    public ChipLayout resized(int newSize, boolean discard) {
        if (!validSize(newSize)) {
            throw new IllegalArgumentException("bad die size " + newSize);
        }
        if (newSize == size) {
            return copy();
        }
        if (!discard && resizeWouldCut(newSize)) {
            throw new IllegalArgumentException("resize would cut content");
        }
        ChipLayout next = new ChipLayout(newSize);
        next.metalLayers = metalLayers;
        next.truthTable = truthTable.copy();
        next.dipPinMap = dipPinMap;
        next.packagePins = packagePins;
        next.markings = markings;
        int limit = Math.min(size, newSize);
        for (int y = 0; y < limit; y++) {
            for (int x = 0; x < limit; x++) {
                int from = index(x, y);
                int to = x + y * newSize;
                next.diffusion[to] = diffusion[from];
                next.flags[to] = flags[from];
                next.polyEdges[to] = polyEdges[from];
                next.viaMask[to] = viaMask[from];
                for (int layer = 0; layer < metalLayers; layer++) {
                    next.metal[layer][to] = metal[layer][from];
                    next.metalEdges[layer][to] = metalEdges[layer][from];
                }
            }
        }
        for (Pin pin : pins()) {
            int[] moved = movedPin(pin, newSize);
            if (moved == null) {
                continue;
            }
            if (next.pins[moved[0] + moved[1] * newSize] != null) {
                if (!discard) {
                    throw new IllegalArgumentException("resize would cut content");
                }
                continue;
            }
            next.pins[moved[0] + moved[1] * newSize] = new Pin(moved[0], moved[1], pin.index(), pin.name(), pin.type());
        }
        for (PinMarker marker : markers()) {
            if (marker.x() < newSize && marker.y() < newSize) {
                next.markers[marker.x() + marker.y() * newSize] = marker;
            }
        }
        next.extendMovedPins(this, newSize);
        next.normalizeAllEdges();
        return next;
    }

    /**
     * Border pins move with the die edge. Carry each metal layer and poly that reached the
     * old pin out to the new pin, on the same layer. A shrink reconnects from the nearest
     * kept conductor that belonged to that pin.
     */
    private void extendMovedPins(ChipLayout source, int newSize) {
        for (Pin pin : source.pins()) {
            int[] moved = source.movedPin(pin, newSize);
            if (moved == null || (moved[0] == pin.x() && moved[1] == pin.y())) {
                continue;
            }
            if (touched(source, pin.x(), pin.y(), true, 0)) {
                int[] anchor = anchor(source, pin, newSize, true, 0);
                if (anchor != null) {
                    bridgePoly(anchor[0], anchor[1], moved[0], moved[1]);
                }
            }
            for (int layer = 0; layer < metalLayers; layer++) {
                if (!touched(source, pin.x(), pin.y(), false, layer)) {
                    continue;
                }
                int[] anchor = anchor(source, pin, newSize, false, layer);
                if (anchor != null) {
                    bridgeMetal(layer, anchor[0], anchor[1], moved[0], moved[1]);
                }
            }
        }
    }

    private static boolean touched(ChipLayout source, int x, int y, boolean poly, int layer) {
        if (conductor(source, x, y, poly, layer)) {
            return true;
        }
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] dir : dirs) {
            int nx = x + dir[0];
            int ny = y + dir[1];
            if (!source.inBounds(nx, ny)) {
                continue;
            }
            boolean linked = poly ? source.polyLinked(x, y, nx, ny) : source.metalLinked(layer, x, y, nx, ny);
            if (linked) {
                return true;
            }
        }
        return false;
    }

    private static boolean conductor(ChipLayout source, int x, int y, boolean poly, int layer) {
        return poly ? source.poly(x, y) : source.metal(layer, x, y);
    }

    private static int[] anchor(ChipLayout source, Pin pin, int newSize, boolean poly, int layer) {
        int x = pin.x();
        int y = pin.y();
        if (x < newSize && y < newSize && conductor(source, x, y, poly, layer)) {
            return new int[] {x, y};
        }
        int[] best = null;
        int bestDist = Integer.MAX_VALUE;
        int[][] steps = inwardSteps(source, pin);
        for (int[] step : steps) {
            int cx = x;
            int cy = y;
            for (int n = 0; n < source.size(); n++) {
                cx += step[0];
                cy += step[1];
                if (!source.inBounds(cx, cy)) {
                    break;
                }
                if (cx < newSize && cy < newSize && conductor(source, cx, cy, poly, layer)) {
                    int dist = Math.abs(cx - x) + Math.abs(cy - y);
                    if (dist < bestDist) {
                        bestDist = dist;
                        best = new int[] {cx, cy};
                    }
                    break;
                }
            }
        }
        return best;
    }

    private static int[][] inwardSteps(ChipLayout source, Pin pin) {
        boolean right = pin.x() == source.size() - 1;
        boolean left = pin.x() == 0;
        boolean bottom = pin.y() == source.size() - 1;
        boolean top = pin.y() == 0;
        if ((right || left) && (bottom || top)) {
            return new int[][] {{right ? -1 : 1, 0}, {0, bottom ? -1 : 1}};
        }
        if (right) {
            return new int[][] {{-1, 0}};
        }
        if (left) {
            return new int[][] {{1, 0}};
        }
        if (bottom) {
            return new int[][] {{0, -1}};
        }
        return new int[][] {{0, 1}};
    }

    private void bridgeMetal(int layer, int x0, int y0, int x1, int y1) {
        int x = x0;
        int y = y0;
        setMetal(layer, x, y, true);
        while (x != x1) {
            int nx = x + Integer.signum(x1 - x);
            setMetal(layer, nx, y, true);
            linkMetal(layer, x, y, nx, y);
            x = nx;
        }
        while (y != y1) {
            int ny = y + Integer.signum(y1 - y);
            setMetal(layer, x, ny, true);
            linkMetal(layer, x, y, x, ny);
            y = ny;
        }
    }

    private void bridgePoly(int x0, int y0, int x1, int y1) {
        int x = x0;
        int y = y0;
        setPoly(x, y, true);
        while (x != x1) {
            int nx = x + Integer.signum(x1 - x);
            setPoly(nx, y, true);
            linkPoly(x, y, nx, y);
            x = nx;
        }
        while (y != y1) {
            int ny = y + Integer.signum(y1 - y);
            setPoly(x, ny, true);
            linkPoly(x, y, x, ny);
            y = ny;
        }
    }

    private int[] movedPin(Pin pin, int newSize) {
        int x = pin.x() == size - 1 ? newSize - 1 : pin.x();
        int y = pin.y() == size - 1 ? newSize - 1 : pin.y();
        if (x < 0 || y < 0 || x >= newSize || y >= newSize) {
            return null;
        }
        if (!(x == 0 || y == 0 || x == newSize - 1 || y == newSize - 1)) {
            return null;
        }
        return new int[] {x, y};
    }

    public Diffusion diffusion(int x, int y) {
        return Diffusion.byId(diffusion[index(x, y)] & 0xFF);
    }

    public void setDiffusion(int x, int y, Diffusion value) {
        Objects.requireNonNull(value, "value");
        int i = index(x, y);
        Diffusion current = Diffusion.byId(diffusion[i] & 0xFF);
        if (value != Diffusion.NONE && current != Diffusion.NONE && current != value) {
            throw new IllegalArgumentException("N-diffusion and P-diffusion cannot share a cell");
        }
        diffusion[i] = (byte) value.id();
    }

    public boolean gate(int x, int y) {
        return (flags[index(x, y)] & BIT_GATE) != 0;
    }

    public void setGate(int x, int y, boolean value) {
        setFlag(x, y, BIT_GATE, value);
    }

    public boolean poly(int x, int y) {
        return (flags[index(x, y)] & BIT_POLY) != 0;
    }

    public void setPoly(int x, int y, boolean value) {
        if (!value) {
            clearEdges(polyEdges, x, y);
        }
        setFlag(x, y, BIT_POLY, value);
    }

    public boolean polyEdge(int x, int y, int edge) {
        return (polyEdges[index(x, y)] & edge) != 0;
    }

    public boolean polyLinked(int x, int y, int nx, int ny) {
        if (!inBounds(x, y) || !inBounds(nx, ny) || !poly(x, y) || !poly(nx, ny)) {
            return false;
        }
        int edge = edgeToward(x, y, nx, ny);
        return edge != 0 && polyEdge(x, y, edge);
    }

    public void linkPoly(int x, int y, int nx, int ny) {
        link(polyEdges, x, y, nx, ny, poly(x, y) && poly(nx, ny), "poly");
    }

    public boolean metal(int x, int y) {
        return metal(0, x, y);
    }

    public boolean metal(int layer, int x, int y) {
        checkLayer(layer);
        return metal[layer][index(x, y)] != 0;
    }

    public void setMetal(int x, int y, boolean value) {
        setMetal(0, x, y, value);
    }

    public void setMetal(int layer, int x, int y, boolean value) {
        checkLayer(layer);
        if (!value) {
            clearEdges(metalEdges[layer], x, y);
        }
        metal[layer][index(x, y)] = (byte) (value ? 1 : 0);
    }

    public boolean metalEdge(int x, int y, int edge) {
        return metalEdge(0, x, y, edge);
    }

    public boolean metalEdge(int layer, int x, int y, int edge) {
        checkLayer(layer);
        return (metalEdges[layer][index(x, y)] & edge) != 0;
    }

    public boolean metalLinked(int x, int y, int nx, int ny) {
        return metalLinked(0, x, y, nx, ny);
    }

    public boolean metalLinked(int layer, int x, int y, int nx, int ny) {
        if (!inBounds(x, y) || !inBounds(nx, ny) || !metal(layer, x, y) || !metal(layer, nx, ny)) {
            return false;
        }
        int edge = edgeToward(x, y, nx, ny);
        return edge != 0 && metalEdge(layer, x, y, edge);
    }

    public void linkMetal(int x, int y, int nx, int ny) {
        linkMetal(0, x, y, nx, ny);
    }

    public void linkMetal(int layer, int x, int y, int nx, int ny) {
        checkLayer(layer);
        link(metalEdges[layer], x, y, nx, ny, metal(layer, x, y) && metal(layer, nx, ny), "metal");
    }

    public boolean via(int x, int y) {
        return via(0, x, y);
    }

    public boolean via(int layer, int x, int y) {
        checkLayer(layer);
        return (viaMask[index(x, y)] & (1 << layer)) != 0;
    }

    public void setVia(int x, int y, boolean value) {
        setVia(0, x, y, value);
    }

    public void setVia(int layer, int x, int y, boolean value) {
        checkLayer(layer);
        int i = index(x, y);
        if (value) {
            viaMask[i] = (byte) (viaMask[i] | (1 << layer));
        } else {
            viaMask[i] = (byte) (viaMask[i] & ~(1 << layer));
        }
    }

    public boolean contactDiff(int x, int y) {
        return via(0, x, y) && diffusionConductor(x, y);
    }

    public void setContactDiff(int x, int y, boolean value) {
        if (value) {
            setMetal(0, x, y, true);
            setVia(0, x, y, true);
        }
    }

    public boolean contactGate(int x, int y) {
        return via(0, x, y) && (gate(x, y) || poly(x, y));
    }

    public void setContactGate(int x, int y, boolean value) {
        if (value) {
            setMetal(0, x, y, true);
            setVia(0, x, y, true);
        }
    }

    public boolean diffusionConductor(int x, int y) {
        return inBounds(x, y) && diffusion(x, y) != Diffusion.NONE && !gate(x, y);
    }

    public boolean channel(int x, int y) {
        return inBounds(x, y) && diffusion(x, y) != Diffusion.NONE && gate(x, y);
    }

    public Pin pin(int x, int y) {
        return pins[index(x, y)];
    }

    public void setPin(Pin pin) {
        Objects.requireNonNull(pin, "pin");
        if (!isBorder(pin.x(), pin.y())) {
            throw new IllegalArgumentException("pins belong on the canvas border");
        }
        pins[index(pin.x(), pin.y())] = pin;
        markers[index(pin.x(), pin.y())] = null;
    }

    public void clearPin(int x, int y) {
        pins[index(x, y)] = null;
    }

    public PinMarker marker(int x, int y) {
        return markers[index(x, y)];
    }

    public void setMarker(PinMarker marker) {
        Objects.requireNonNull(marker, "marker");
        if (!inBounds(marker.x(), marker.y())) {
            throw new IllegalArgumentException("marker out of bounds");
        }
        if (pins[index(marker.x(), marker.y())] != null) {
            return;
        }
        markers[index(marker.x(), marker.y())] = marker;
    }

    public void clearMarker(int x, int y) {
        markers[index(x, y)] = null;
    }

    public List<PinMarker> markers() {
        List<PinMarker> list = new ArrayList<>();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                PinMarker marker = markers[index(x, y)];
                if (marker != null) {
                    list.add(marker);
                }
            }
        }
        return List.copyOf(list);
    }

    /** True when the canvas holds a drawing, a pin, or a truth-table row. A blank die is not a design. */
    public boolean hasDesign() {
        if (!pins().isEmpty() || !markers().isEmpty() || !truthTable.isEmpty()) {
            return true;
        }
        for (int i = 0; i < cells; i++) {
            if (diffusion[i] != 0 || flags[i] != 0 || polyEdges[i] != 0 || viaMask[i] != 0) {
                return true;
            }
        }
        for (int layer = 0; layer < metalLayers; layer++) {
            for (int i = 0; i < cells; i++) {
                if (metal[layer][i] != 0 || metalEdges[layer][i] != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    public List<Pin> pins() {
        List<Pin> list = new ArrayList<>();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                Pin pin = pins[index(x, y)];
                if (pin != null) {
                    list.add(pin);
                }
            }
        }
        return List.copyOf(list);
    }

    public int nextPinIndex() {
        int next = 1;
        for (Pin pin : pins) {
            if (pin != null) {
                next = Math.max(next, pin.index() + 1);
            }
        }
        return next;
    }

    public TruthTable truthTable() {
        return truthTable.copy();
    }

    public void setTruthTable(TruthTable truthTable) {
        this.truthTable = truthTable == null ? TruthTable.empty() : truthTable.copy();
    }

    public DipPinMap dipPinMap() {
        return dipPinMap;
    }

    public void setDipPinMap(DipPinMap dipPinMap) {
        this.dipPinMap = dipPinMap == null ? DipPinMap.empty() : dipPinMap;
    }

    public int packagePins() {
        return packagePins;
    }

    public void setPackagePins(int packagePins) {
        this.packagePins = packagePins;
    }

    public LidMarkings markings() {
        return markings;
    }

    public void setMarkings(LidMarkings markings) {
        this.markings = markings == null ? LidMarkings.empty() : markings;
    }

    public boolean isEmpty(int x, int y) {
        int i = index(x, y);
        if (diffusion[i] != 0 || flags[i] != 0 || polyEdges[i] != 0 || viaMask[i] != 0 || pins[i] != null || markers[i] != null) {
            return false;
        }
        for (int layer = 0; layer < metalLayers; layer++) {
            if (metal[layer][i] != 0 || metalEdges[layer][i] != 0) {
                return false;
            }
        }
        return true;
    }

    public void erase(int x, int y) {
        clearEdges(polyEdges, x, y);
        for (int layer = 0; layer < metalLayers; layer++) {
            clearEdges(metalEdges[layer], x, y);
            metal[layer][index(x, y)] = 0;
        }
        int i = index(x, y);
        diffusion[i] = 0;
        flags[i] = 0;
        viaMask[i] = 0;
        pins[i] = null;
        markers[i] = null;
    }

    public void clear() {
        Arrays.fill(diffusion, (byte) 0);
        Arrays.fill(flags, (byte) 0);
        Arrays.fill(polyEdges, (byte) 0);
        Arrays.fill(viaMask, (byte) 0);
        for (int layer = 0; layer < MAX_METAL_LAYERS; layer++) {
            Arrays.fill(metal[layer], (byte) 0);
            Arrays.fill(metalEdges[layer], (byte) 0);
        }
        Arrays.fill(pins, null);
        Arrays.fill(markers, null);
        metalLayers = 1;
        truthTable = TruthTable.empty();
        dipPinMap = DipPinMap.empty();
        packagePins = 0;
        markings = LidMarkings.empty();
    }

    public byte[] toBytes() {
        try {
            ByteArrayOutputStream body = new ByteArrayOutputStream(cells * (4 + metalLayers * 2) + 128);
            DataOutputStream out = new DataOutputStream(body);
            writeBody(out);
            out.flush();
            byte[] plain = body.toByteArray();
            byte[] packed = deflate(plain);
            ByteArrayOutputStream raw = new ByteArrayOutputStream(packed.length + 16);
            DataOutputStream header = new DataOutputStream(raw);
            header.writeInt(markings.isEmpty() ? (markers().isEmpty() ? MAGIC_V6 : MAGIC_V7) : MAGIC_V8);
            header.writeByte(size);
            header.writeByte(metalLayers);
            header.writeInt(plain.length);
            header.writeInt(packed.length);
            header.write(packed);
            header.flush();
            return raw.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private void writeBody(DataOutputStream out) throws IOException {
        for (int i = 0; i < cells; i++) {
            out.writeByte(diffusion[i]);
            out.writeByte(flags[i]);
            out.writeByte(polyEdges[i]);
            out.writeByte(viaMask[i]);
            for (int layer = 0; layer < metalLayers; layer++) {
                out.writeByte(metal[layer][i]);
                out.writeByte(metalEdges[layer][i]);
            }
        }
        List<Pin> pinList = pins();
        out.writeShort(pinList.size());
        for (Pin pin : pinList) {
            out.writeByte(pin.x());
            out.writeByte(pin.y());
            out.writeShort(pin.index());
            out.writeByte(pin.type().ordinal());
            out.writeUTF(pin.name());
        }
        writeTruth(out, truthTable);
        writeDipMap(out, dipPinMap);
        out.writeByte(packagePins);
        List<PinMarker> markerList = markers();
        if (!markerList.isEmpty() || !markings.isEmpty()) {
            out.writeShort(markerList.size());
            for (PinMarker marker : markerList) {
                out.writeByte(marker.x());
                out.writeByte(marker.y());
                out.writeUTF(marker.name());
            }
        }
        if (!markings.isEmpty()) {
            byte[] blob = markings.toBytes();
            out.writeInt(blob.length);
            out.write(blob);
        }
    }

    public static ChipLayout fromBytes(byte[] data) {
        Objects.requireNonNull(data, "data");
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            int magic = in.readInt();
            if (magic == MAGIC_V8) {
                return readV8(in);
            }
            if (magic == MAGIC_V7) {
                return readV7(in);
            }
            if (magic == MAGIC_V6) {
                return readV6(in);
            }
            if (magic == MAGIC_V5) {
                return readV5(in);
            }
            if (magic == MAGIC) {
                return readV4(in);
            }
            if (magic == MAGIC_V3) {
                return readV3(in);
            }
            if (magic == MAGIC_V2 || magic == MAGIC_V1) {
                return readLegacy(in, magic == MAGIC_V1);
            }
            throw new IllegalArgumentException("bad blueprint magic");
        } catch (IOException exception) {
            throw new IllegalArgumentException("truncated blueprint", exception);
        }
    }

    public String toBase64() {
        return Base64.getEncoder().encodeToString(toBytes());
    }

    public static ChipLayout fromBase64(String encoded) {
        try {
            return fromBytes(Base64.getDecoder().decode(encoded));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("blueprint base64", exception);
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ChipLayout other) || size != other.size || metalLayers != other.metalLayers || !truthTable.equals(other.truthTable)
                || !dipPinMap.equals(other.dipPinMap) || packagePins != other.packagePins
                || !markings.equals(other.markings)) {
            return false;
        }
        if (!Arrays.equals(diffusion, other.diffusion) || !Arrays.equals(flags, other.flags)
                || !Arrays.equals(polyEdges, other.polyEdges) || !Arrays.equals(viaMask, other.viaMask)
                || !Arrays.equals(pins, other.pins) || !Arrays.equals(markers, other.markers)) {
            return false;
        }
        for (int layer = 0; layer < metalLayers; layer++) {
            if (!Arrays.equals(metal[layer], other.metal[layer]) || !Arrays.equals(metalEdges[layer], other.metalEdges[layer])) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int result = size;
        result = 31 * result + Arrays.hashCode(diffusion);
        result = 31 * result + Arrays.hashCode(flags);
        result = 31 * result + metalLayers;
        result = 31 * result + truthTable.hashCode();
        result = 31 * result + dipPinMap.hashCode();
        result = 31 * result + packagePins;
        result = 31 * result + markings.hashCode();
        return result;
    }

    private static ChipLayout readV8(DataInputStream in) throws IOException {
        return readCompressed(in, true, true);
    }

    private static ChipLayout readV7(DataInputStream in) throws IOException {
        return readCompressed(in, true, false);
    }

    private static ChipLayout readV6(DataInputStream in) throws IOException {
        return readCompressed(in, false, false);
    }

    private static ChipLayout readCompressed(DataInputStream in, boolean markers, boolean lid) throws IOException {
        int size = in.readUnsignedByte();
        int layers = in.readUnsignedByte();
        int plainLength = in.readInt();
        int packedLength = in.readInt();
        if (!validSize(size) || layers < 1 || layers > MAX_METAL_LAYERS) {
            throw new IllegalArgumentException("bad die header");
        }
        if (plainLength < 0 || plainLength > 2_000_000 || packedLength < 0 || packedLength > 2_000_000) {
            throw new IllegalArgumentException("blueprint payload is too large");
        }
        byte[] packed = in.readNBytes(packedLength);
        if (packed.length != packedLength || in.read() != -1) {
            throw new IllegalArgumentException("truncated blueprint");
        }
        byte[] plain = inflate(packed, plainLength);
        DataInputStream body = new DataInputStream(new ByteArrayInputStream(plain));
        ChipLayout layout = new ChipLayout(size);
        layout.metalLayers = layers;
        readCells(body, layout);
        readPins(body, layout, true);
        layout.truthTable = readTruth(body);
        layout.dipPinMap = readDipMap(body);
        layout.packagePins = body.readUnsignedByte();
        if (markers) {
            readMarkers(body, layout);
        }
        if (lid) {
            int length = body.readInt();
            if (length < 0 || length > 1_000_000) {
                throw new IllegalArgumentException("bad lid markings");
            }
            layout.markings = LidMarkings.fromBytes(body.readNBytes(length));
        }
        if (body.read() != -1) {
            throw new IllegalArgumentException("trailing blueprint bytes");
        }
        layout.normalizeAllEdges();
        return layout;
    }

    private static void readMarkers(DataInputStream in, ChipLayout layout) throws IOException {
        int count = in.readUnsignedShort();
        if (count > layout.cells) {
            throw new IllegalArgumentException("too many markers");
        }
        for (int n = 0; n < count; n++) {
            int x = in.readUnsignedByte();
            int y = in.readUnsignedByte();
            String name = in.readUTF();
            if (!layout.inBounds(x, y) || name.length() > 32 || layout.markers[x + y * layout.size] != null || layout.pins[x + y * layout.size] != null) {
                throw new IllegalArgumentException("bad marker");
            }
            layout.markers[x + y * layout.size] = new PinMarker(x, y, name);
        }
    }

    private static void readCells(DataInputStream in, ChipLayout layout) throws IOException {
        for (int i = 0; i < layout.cells; i++) {
            int dopant = in.readUnsignedByte();
            int cellFlags = in.readUnsignedByte();
            int poly = in.readUnsignedByte();
            int vias = in.readUnsignedByte();
            if (dopant > 2) {
                throw new IllegalArgumentException("bad diffusion at cell " + i);
            }
            if ((cellFlags & ~(BIT_GATE | BIT_POLY)) != 0 || (poly & ~KNOWN_EDGES) != 0 || (vias & ~((1 << layout.metalLayers) - 1)) != 0) {
                throw new IllegalArgumentException("bad cell data at " + i);
            }
            layout.diffusion[i] = (byte) dopant;
            layout.flags[i] = (byte) cellFlags;
            layout.polyEdges[i] = (byte) poly;
            layout.viaMask[i] = (byte) vias;
            for (int layer = 0; layer < layout.metalLayers; layer++) {
                int present = in.readUnsignedByte();
                int edges = in.readUnsignedByte();
                if (present > 1 || (edges & ~KNOWN_EDGES) != 0) {
                    throw new IllegalArgumentException("bad metal at cell " + i);
                }
                layout.metal[layer][i] = (byte) present;
                layout.metalEdges[layer][i] = (byte) edges;
            }
        }
    }

    private static byte[] deflate(byte[] plain) {
        java.util.zip.Deflater deflater = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_SPEED);
        deflater.setInput(plain);
        deflater.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(64, plain.length / 4));
        byte[] buffer = new byte[4096];
        while (!deflater.finished()) {
            int count = deflater.deflate(buffer);
            out.write(buffer, 0, count);
        }
        deflater.end();
        return out.toByteArray();
    }

    private static byte[] inflate(byte[] packed, int plainLength) {
        try {
            java.util.zip.Inflater inflater = new java.util.zip.Inflater();
            inflater.setInput(packed);
            byte[] plain = new byte[plainLength];
            int written = inflater.inflate(plain);
            boolean finished = inflater.finished();
            inflater.end();
            if (!finished || written != plainLength) {
                throw new IllegalArgumentException("bad blueprint compression");
            }
            return plain;
        } catch (java.util.zip.DataFormatException exception) {
            throw new IllegalArgumentException("bad blueprint compression", exception);
        }
    }

    private static ChipLayout readV5(DataInputStream in) throws IOException {
        ChipLayout layout = readV4(in, false);
        layout.packagePins = in.readUnsignedByte();
        if (in.read() != -1) {
            throw new IllegalArgumentException("trailing blueprint bytes");
        }
        return layout;
    }

    private static ChipLayout readV4(DataInputStream in) throws IOException {
        return readV4(in, true);
    }

    private static ChipLayout readV4(DataInputStream in, boolean trailing) throws IOException {
        ChipLayout layout = readV3(in, false);
        layout.dipPinMap = readDipMap(in);
        if (trailing && in.read() != -1) {
            throw new IllegalArgumentException("trailing blueprint bytes");
        }
        return layout;
    }

    private static ChipLayout readV3(DataInputStream in) throws IOException {
        return readV3(in, true);
    }

    private static ChipLayout readV3(DataInputStream in, boolean trailing) throws IOException {
        int size = in.readUnsignedByte();
        int layers = in.readUnsignedByte();
        if (size != SIZE) {
            throw new IllegalArgumentException("unexpected canvas size " + size);
        }
        if (layers < 1 || layers > MAX_METAL_LAYERS) {
            throw new IllegalArgumentException("bad metal layer count " + layers);
        }
        ChipLayout layout = new ChipLayout();
        layout.metalLayers = layers;
        for (int i = 0; i < CELLS; i++) {
            int dopant = in.readUnsignedByte();
            int cellFlags = in.readUnsignedByte();
            int poly = in.readUnsignedByte();
            int vias = in.readUnsignedByte();
            if (dopant > 2) {
                throw new IllegalArgumentException("bad diffusion at cell " + i);
            }
            if ((cellFlags & ~(BIT_GATE | BIT_POLY)) != 0 || (poly & ~KNOWN_EDGES) != 0 || (vias & ~((1 << layers) - 1)) != 0) {
                throw new IllegalArgumentException("bad cell data at " + i);
            }
            layout.diffusion[i] = (byte) dopant;
            layout.flags[i] = (byte) cellFlags;
            layout.polyEdges[i] = (byte) poly;
            layout.viaMask[i] = (byte) vias;
            for (int layer = 0; layer < layers; layer++) {
                int present = in.readUnsignedByte();
                int edges = in.readUnsignedByte();
                if (present > 1 || (edges & ~KNOWN_EDGES) != 0) {
                    throw new IllegalArgumentException("bad metal at cell " + i);
                }
                layout.metal[layer][i] = (byte) present;
                layout.metalEdges[layer][i] = (byte) edges;
            }
        }
        readPins(in, layout, true);
        layout.truthTable = readTruth(in);
        if (trailing && in.read() != -1) {
            throw new IllegalArgumentException("trailing blueprint bytes");
        }
        layout.normalizeAllEdges();
        return layout;
    }

    private static void writeDipMap(DataOutputStream out, DipPinMap map) throws IOException {
        int[] raw = map.raw();
        int count = 0;
        for (int pin : raw) {
            if (pin != 0) {
                count++;
            }
        }
        out.writeShort(count);
        for (int index = 0; index < raw.length; index++) {
            if (raw[index] != 0) {
                out.writeShort(index);
                out.writeByte(raw[index]);
            }
        }
    }

    private static DipPinMap readDipMap(DataInputStream in) throws IOException {
        int count = in.readUnsignedShort();
        if (count > 512) {
            throw new IllegalArgumentException("too many dip assignments");
        }
        DipPinMap map = DipPinMap.empty();
        for (int i = 0; i < count; i++) {
            int index = in.readUnsignedShort();
            int packagePin = in.readUnsignedByte();
            if (packagePin != 0 && !DipPackage.validPin(packagePin)) {
                throw new IllegalArgumentException("bad dip pin");
            }
            map = map.with(index, packagePin);
        }
        return map;
    }

    private static ChipLayout readLegacy(DataInputStream in, boolean v1) throws IOException {
        int size = in.readUnsignedByte();
        if (size != SIZE) {
            throw new IllegalArgumentException("unexpected canvas size " + size);
        }
        ChipLayout layout = new ChipLayout();
        boolean[] metal1 = new boolean[CELLS];
        boolean[] metal2 = new boolean[CELLS];
        int allowed = v1 ? LEGACY_BITS : V2_BITS;
        for (int i = 0; i < CELLS; i++) {
            int dopant = in.readUnsignedByte();
            int cellFlags = in.readUnsignedByte();
            if (dopant > 2 || (cellFlags & ~allowed) != 0) {
                throw new IllegalArgumentException("bad legacy cell " + i);
            }
            layout.diffusion[i] = (byte) dopant;
            if ((cellFlags & BIT_GATE) != 0) {
                layout.flags[i] = (byte) (layout.flags[i] | BIT_GATE);
            }
            metal1[i] = (cellFlags & BIT_METAL) != 0;
            metal2[i] = v1 && (cellFlags & BIT_METAL2) != 0;
            if (metal1[i] || metal2[i]) {
                layout.metal[0][i] = 1;
            }
            if ((cellFlags & (BIT_VIA | BIT_CONTACT_DIFF | BIT_CONTACT_GATE)) != 0) {
                layout.viaMask[i] = 1;
                layout.metal[0][i] = 1;
            }
            if (!v1) {
                int edges = in.readUnsignedByte();
                if ((edges & ~KNOWN_EDGES) != 0) {
                    throw new IllegalArgumentException("bad metal edges at cell " + i);
                }
                layout.metalEdges[0][i] = (byte) edges;
            }
        }
        readPins(in, layout, false);
        if (in.read() != -1) {
            throw new IllegalArgumentException("trailing blueprint bytes");
        }
        if (v1) {
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    int i = x + y * SIZE;
                    if (x + 1 < SIZE && ((metal1[i] && metal1[i + 1]) || (metal2[i] && metal2[i + 1]))) {
                        layout.linkMetal(0, x, y, x + 1, y);
                    }
                    if (y + 1 < SIZE && ((metal1[i] && metal1[i + SIZE]) || (metal2[i] && metal2[i + SIZE]))) {
                        layout.linkMetal(0, x, y, x, y + 1);
                    }
                }
            }
        }
        layout.normalizeAllEdges();
        return layout;
    }

    private static void readPins(DataInputStream in, ChipLayout layout, boolean typed) throws IOException {
        int pinCount = in.readUnsignedShort();
        if (pinCount > layout.cells) {
            throw new IllegalArgumentException("too many pins");
        }
        for (int n = 0; n < pinCount; n++) {
            int x = in.readUnsignedByte();
            int y = in.readUnsignedByte();
            int index = in.readUnsignedShort();
            PinType type = typed ? PinType.byId(in.readUnsignedByte()) : PinType.INPUT;
            String name = in.readUTF();
            if (!layout.isBorder(x, y) || name.length() > 32 || layout.pins[x + y * layout.size] != null) {
                throw new IllegalArgumentException("bad pin");
            }
            layout.pins[x + y * layout.size] = new Pin(x, y, index, name, type);
        }
    }

    private static void writeTruth(DataOutputStream out, TruthTable table) throws IOException {
        out.writeShort(table.inputs().size());
        for (String name : table.inputs()) {
            out.writeUTF(name);
        }
        out.writeShort(table.outputs().size());
        for (String name : table.outputs()) {
            out.writeUTF(name);
        }
        out.writeShort(table.rowCount());
        for (int row = 0; row < table.rowCount(); row++) {
            for (int col = 0; col < table.inputs().size(); col++) {
                out.writeByte(table.input(row, col).ordinal());
            }
            for (int col = 0; col < table.outputs().size(); col++) {
                out.writeByte(table.output(row, col).ordinal());
            }
        }
    }

    private static TruthTable readTruth(DataInputStream in) throws IOException {
        int inputCount = in.readUnsignedShort();
        List<String> inputs = new ArrayList<>();
        for (int i = 0; i < inputCount; i++) {
            inputs.add(in.readUTF());
        }
        int outputCount = in.readUnsignedShort();
        List<String> outputs = new ArrayList<>();
        for (int i = 0; i < outputCount; i++) {
            outputs.add(in.readUTF());
        }
        int rows = in.readUnsignedShort();
        if (rows > 256 || inputCount > 32 || outputCount > 32) {
            throw new IllegalArgumentException("truth table too large");
        }
        List<TruthSymbol[]> inputRows = new ArrayList<>();
        List<TruthSymbol[]> outputRows = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            TruthSymbol[] inRow = new TruthSymbol[inputCount];
            for (int col = 0; col < inputCount; col++) {
                inRow[col] = TruthSymbol.values()[in.readUnsignedByte()];
            }
            TruthSymbol[] outRow = new TruthSymbol[outputCount];
            for (int col = 0; col < outputCount; col++) {
                outRow[col] = TruthSymbol.values()[in.readUnsignedByte()];
            }
            inputRows.add(inRow);
            outputRows.add(outRow);
        }
        return new TruthTable(inputs, outputs, inputRows, outputRows);
    }

    private void normalizeAllEdges() {
        normalize(polyEdges, (x, y) -> poly(x, y));
        for (int layer = 0; layer < metalLayers; layer++) {
            int current = layer;
            normalize(metalEdges[layer], (x, y) -> metal(current, x, y));
        }
    }

    private void normalize(byte[] edges, Present present) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int i = index(x, y);
                if (!present.at(x, y)) {
                    edges[i] = 0;
                    continue;
                }
                int kept = 0;
                if (x + 1 < size && present.at(x + 1, y) && ((edges[i] & EDGE_EAST) != 0 || (edges[index(x + 1, y)] & EDGE_WEST) != 0)) {
                    kept |= EDGE_EAST;
                    edges[index(x + 1, y)] |= EDGE_WEST;
                }
                if (y + 1 < size && present.at(x, y + 1) && ((edges[i] & EDGE_SOUTH) != 0 || (edges[index(x, y + 1)] & EDGE_NORTH) != 0)) {
                    kept |= EDGE_SOUTH;
                    edges[index(x, y + 1)] |= EDGE_NORTH;
                }
                if (x > 0 && (edges[i] & EDGE_WEST) != 0 && present.at(x - 1, y)) {
                    kept |= EDGE_WEST;
                }
                if (y > 0 && (edges[i] & EDGE_NORTH) != 0 && present.at(x, y - 1)) {
                    kept |= EDGE_NORTH;
                }
                edges[i] = (byte) kept;
            }
        }
    }

    private void clearEdges(byte[] edges, int x, int y) {
        if (x + 1 < size) {
            edges[index(x + 1, y)] = (byte) (edges[index(x + 1, y)] & ~EDGE_WEST);
        }
        if (x > 0) {
            edges[index(x - 1, y)] = (byte) (edges[index(x - 1, y)] & ~EDGE_EAST);
        }
        if (y + 1 < size) {
            edges[index(x, y + 1)] = (byte) (edges[index(x, y + 1)] & ~EDGE_NORTH);
        }
        if (y > 0) {
            edges[index(x, y - 1)] = (byte) (edges[index(x, y - 1)] & ~EDGE_SOUTH);
        }
        edges[index(x, y)] = 0;
    }

    private void link(byte[] edges, int x, int y, int nx, int ny, boolean bothPresent, String what) {
        int edge = edgeToward(x, y, nx, ny);
        if (edge == 0 || !bothPresent) {
            throw new IllegalArgumentException(what + " bridge needs orthogonal neighbors");
        }
        edges[index(x, y)] = (byte) (edges[index(x, y)] | edge);
        edges[index(nx, ny)] = (byte) (edges[index(nx, ny)] | opposite(edge));
    }

    static int edgeToward(int x, int y, int nx, int ny) {
        if (nx == x + 1 && ny == y) {
            return EDGE_EAST;
        }
        if (nx == x - 1 && ny == y) {
            return EDGE_WEST;
        }
        if (ny == y + 1 && nx == x) {
            return EDGE_SOUTH;
        }
        if (ny == y - 1 && nx == x) {
            return EDGE_NORTH;
        }
        return 0;
    }

    static int opposite(int edge) {
        return switch (edge) {
            case EDGE_EAST -> EDGE_WEST;
            case EDGE_WEST -> EDGE_EAST;
            case EDGE_SOUTH -> EDGE_NORTH;
            case EDGE_NORTH -> EDGE_SOUTH;
            default -> 0;
        };
    }

    private void setFlag(int x, int y, int bit, boolean value) {
        int i = index(x, y);
        if (value) {
            flags[i] = (byte) (flags[i] | bit);
        } else {
            flags[i] = (byte) (flags[i] & ~bit);
        }
    }

    private void checkLayer(int layer) {
        if (layer < 0 || layer >= metalLayers) {
            throw new IllegalArgumentException("metal layer " + layer);
        }
    }

    private int index(int x, int y) {
        if (!inBounds(x, y)) {
            throw new IndexOutOfBoundsException(x + "," + y);
        }
        return x + y * size;
    }

    @FunctionalInterface
    private interface Present {
        boolean at(int x, int y);
    }
}
