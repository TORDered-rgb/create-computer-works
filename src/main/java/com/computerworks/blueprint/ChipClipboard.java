package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.List;

/**
 * Rectangular copy of every layer. Bridges that crossed the selection edge are dropped.
 */
public final class ChipClipboard {
    private final int width;
    private final int height;
    private final int metalLayers;
    private final byte[] diffusion;
    private final boolean[] gate;
    private final boolean[] poly;
    private final byte[] polyEdges;
    private final byte[] viaMask;
    private final boolean[][] metal;
    private final byte[][] metalEdges;
    private final List<Pin> pins;
    private final List<PinMarker> markers;

    private ChipClipboard(int width, int height, int metalLayers) {
        this.width = width;
        this.height = height;
        this.metalLayers = metalLayers;
        int cells = width * height;
        diffusion = new byte[cells];
        gate = new boolean[cells];
        poly = new boolean[cells];
        polyEdges = new byte[cells];
        viaMask = new byte[cells];
        metal = new boolean[metalLayers][cells];
        metalEdges = new byte[metalLayers][cells];
        pins = new ArrayList<>();
        markers = new ArrayList<>();
    }

    public static ChipClipboard copy(ChipLayout layout, int x0, int y0, int x1, int y1) {
        int left = Math.min(x0, x1);
        int right = Math.max(x0, x1);
        int top = Math.min(y0, y1);
        int bottom = Math.max(y0, y1);
        ChipClipboard clip = new ChipClipboard(right - left + 1, bottom - top + 1, layout.metalLayers());
        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                int i = (x - left) + (y - top) * clip.width;
                clip.diffusion[i] = (byte) layout.diffusion(x, y).id();
                clip.gate[i] = layout.gate(x, y);
                clip.poly[i] = layout.poly(x, y);
                clip.viaMask[i] = viaByte(layout, x, y);
                if (x < right && layout.polyLinked(x, y, x + 1, y)) {
                    clip.polyEdges[i] |= ChipLayout.EDGE_EAST;
                    clip.polyEdges[i + 1] |= ChipLayout.EDGE_WEST;
                }
                if (y < bottom && layout.polyLinked(x, y, x, y + 1)) {
                    clip.polyEdges[i] |= ChipLayout.EDGE_SOUTH;
                    clip.polyEdges[i + clip.width] |= ChipLayout.EDGE_NORTH;
                }
                for (int layer = 0; layer < clip.metalLayers; layer++) {
                    clip.metal[layer][i] = layout.metal(layer, x, y);
                    if (x < right && layout.metalLinked(layer, x, y, x + 1, y)) {
                        clip.metalEdges[layer][i] |= ChipLayout.EDGE_EAST;
                        clip.metalEdges[layer][i + 1] |= ChipLayout.EDGE_WEST;
                    }
                    if (y < bottom && layout.metalLinked(layer, x, y, x, y + 1)) {
                        clip.metalEdges[layer][i] |= ChipLayout.EDGE_SOUTH;
                        clip.metalEdges[layer][i + clip.width] |= ChipLayout.EDGE_NORTH;
                    }
                }
                Pin pin = layout.pin(x, y);
                if (pin != null) {
                    clip.pins.add(new Pin(x - left, y - top, pin.index(), pin.name(), pin.type()));
                }
                PinMarker marker = layout.marker(x, y);
                if (marker != null) {
                    clip.markers.add(new PinMarker(x - left, y - top, marker.name()));
                }
            }
        }
        return clip;
    }

    public ChipClipboard rotateClockwise() {
        ChipClipboard rotated = new ChipClipboard(height, width, metalLayers);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int from = x + y * width;
                int nx = height - 1 - y;
                int ny = x;
                int to = nx + ny * rotated.width;
                rotated.diffusion[to] = diffusion[from];
                rotated.gate[to] = gate[from];
                rotated.poly[to] = poly[from];
                rotated.viaMask[to] = viaMask[from];
                rotated.polyEdges[to] = rotateEdges(polyEdges[from]);
                for (int layer = 0; layer < metalLayers; layer++) {
                    rotated.metal[layer][to] = metal[layer][from];
                    rotated.metalEdges[layer][to] = rotateEdges(metalEdges[layer][from]);
                }
            }
        }
        for (Pin pin : pins) {
            rotated.pins.add(new Pin(height - 1 - pin.y(), pin.x(), pin.index(), pin.name(), pin.type()));
        }
        for (PinMarker marker : markers) {
            rotated.markers.add(new PinMarker(height - 1 - marker.y(), marker.x(), marker.name()));
        }
        return rotated;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public EditResult paste(ChipLayout layout, int originX, int originY) {
        return paste(layout, originX, originY, true, false);
    }

    /**
     * Library insert: a pin that lands on the die edge stays a real pin.
     * A pin that lands inside the die becomes an informational marker.
     */
    public EditResult pasteLibrary(ChipLayout layout, int originX, int originY) {
        return paste(layout, originX, originY, false, true);
    }

    /** Writes the selection at the origin. Template storage keeps pins even when they are not on the canvas border. */
    /** Layout of this clipboard at the origin, using the same pin rules as the matching paste. */
    public ChipLayout preview(boolean library) {
        int size = stampSize();
        ChipLayout empty = ChipLayout.empty(size);
        if (metalLayers > 1) {
            empty.setMetalLayers(metalLayers);
        }
        EditResult result = paste(empty, 0, 0, false, library);
        return result.applied() ? result.layout() : empty;
    }

    public ChipLayout stampLayout() {
        int size = stampSize();
        EditResult result = paste(ChipLayout.empty(size), 0, 0, false, true);
        return result.applied() ? result.layout() : ChipLayout.empty(size);
    }

    private int stampSize() {
        int side = Math.max(width, height);
        int size = ChipLayout.MAX_SIZE;
        for (int preset : ChipLayout.DIE_SIZES) {
            if (preset >= side) {
                return preset;
            }
        }
        return size;
    }

    private EditResult paste(ChipLayout layout, int originX, int originY, boolean pinsMustBeBorder, boolean interiorPinsBecomeMarkers) {
        ChipLayout copy = layout.copy();
        if (metalLayers > copy.metalLayers()) {
            copy.setMetalLayers(metalLayers);
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int tx = originX + x;
                int ty = originY + y;
                if (!layout.inBounds(tx, ty)) {
                    return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
                }
                int i = x + y * width;
                Diffusion incoming = Diffusion.byId(diffusion[i] & 0xFF);
                Diffusion existing = copy.diffusion(tx, ty);
                if (incoming != Diffusion.NONE && existing != Diffusion.NONE && incoming != existing) {
                    return EditResult.rejected(layout, BlueprintMessages.DIFFUSION_CONFLICT);
                }
                if (poly[i] && (incoming != Diffusion.NONE || existing != Diffusion.NONE)) {
                    return EditResult.rejected(layout, BlueprintMessages.POLY_ON_DIFFUSION);
                }
            }
        }
        for (Pin pin : pins) {
            int tx = originX + pin.x();
            int ty = originY + pin.y();
            if (pinsMustBeBorder && !layout.isBorder(tx, ty)) {
                return EditResult.rejected(layout, BlueprintMessages.PIN_BORDER);
            }
        }
        for (PinMarker marker : markers) {
            int tx = originX + marker.x();
            int ty = originY + marker.y();
            if (!layout.inBounds(tx, ty)) {
                return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
            }
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int tx = originX + x;
                int ty = originY + y;
                int i = x + y * width;
                Diffusion incoming = Diffusion.byId(diffusion[i] & 0xFF);
                if (incoming != Diffusion.NONE) {
                    copy.setDiffusion(tx, ty, incoming);
                }
                if (gate[i]) {
                    copy.setGate(tx, ty, true);
                }
                if (poly[i]) {
                    copy.setPoly(tx, ty, true);
                }
                for (int layer = 0; layer < metalLayers; layer++) {
                    if (metal[layer][i]) {
                        copy.setMetal(layer, tx, ty, true);
                    }
                    if ((viaMask[i] & (1 << layer)) != 0) {
                        copy.setVia(layer, tx, ty, true);
                    }
                }
            }
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int i = x + y * width;
                if ((polyEdges[i] & ChipLayout.EDGE_EAST) != 0 && x + 1 < width) {
                    copy.linkPoly(originX + x, originY + y, originX + x + 1, originY + y);
                }
                if ((polyEdges[i] & ChipLayout.EDGE_SOUTH) != 0 && y + 1 < height) {
                    copy.linkPoly(originX + x, originY + y, originX + x, originY + y + 1);
                }
                for (int layer = 0; layer < metalLayers; layer++) {
                    if ((metalEdges[layer][i] & ChipLayout.EDGE_EAST) != 0 && x + 1 < width && copy.metal(layer, originX + x + 1, originY + y)) {
                        copy.linkMetal(layer, originX + x, originY + y, originX + x + 1, originY + y);
                    }
                    if ((metalEdges[layer][i] & ChipLayout.EDGE_SOUTH) != 0 && y + 1 < height && copy.metal(layer, originX + x, originY + y + 1)) {
                        copy.linkMetal(layer, originX + x, originY + y, originX + x, originY + y + 1);
                    }
                }
            }
        }
        for (Pin pin : pins) {
            int tx = originX + pin.x();
            int ty = originY + pin.y();
            if (interiorPinsBecomeMarkers && !copy.isBorder(tx, ty)) {
                copy.setMarker(new PinMarker(tx, ty, pin.name()));
            } else {
                copy.setPin(new Pin(tx, ty, copy.nextPinIndex(), pin.name(), pin.type()));
            }
        }
        for (PinMarker marker : markers) {
            int tx = originX + marker.x();
            int ty = originY + marker.y();
            if (copy.isBorder(tx, ty) && copy.pin(tx, ty) == null) {
                copy.setPin(new Pin(tx, ty, copy.nextPinIndex(), marker.name(), PinType.INPUT));
            } else {
                copy.setMarker(new PinMarker(tx, ty, marker.name()));
            }
        }
        return EditResult.changed(copy);
    }

    public ChipLayout stampPreview() {
        int size = stampSize();
        ChipLayout preview = ChipLayout.empty(size);
        if (metalLayers > 1) {
            preview.setMetalLayers(metalLayers);
        }
        paste(preview, 0, 0, true, false);
        EditResult result = paste(ChipLayout.empty(size), 0, 0, true, false);
        return result.applied() ? result.layout() : preview;
    }

    public byte[] toBytes() {
        ChipLayout layout = ChipLayout.empty();
        if (metalLayers > 1) {
            layout.setMetalLayers(metalLayers);
        }
        return stampLayout().toBytes();
    }

    public static ChipClipboard fromBytes(byte[] data, int width, int height) {
        return copy(ChipLayout.fromBytes(data), 0, 0, width - 1, height - 1);
    }

    private static byte viaByte(ChipLayout layout, int x, int y) {
        int mask = 0;
        for (int layer = 0; layer < layout.metalLayers(); layer++) {
            if (layout.via(layer, x, y)) {
                mask |= 1 << layer;
            }
        }
        return (byte) mask;
    }

    private static byte rotateEdges(byte edges) {
        int rotated = 0;
        if ((edges & ChipLayout.EDGE_EAST) != 0) {
            rotated |= ChipLayout.EDGE_SOUTH;
        }
        if ((edges & ChipLayout.EDGE_SOUTH) != 0) {
            rotated |= ChipLayout.EDGE_WEST;
        }
        if ((edges & ChipLayout.EDGE_WEST) != 0) {
            rotated |= ChipLayout.EDGE_NORTH;
        }
        if ((edges & ChipLayout.EDGE_NORTH) != 0) {
            rotated |= ChipLayout.EDGE_EAST;
        }
        return (byte) rotated;
    }
}
