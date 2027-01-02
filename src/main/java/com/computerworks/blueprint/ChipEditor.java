package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.List;

/**
 * Gameplay edits on a {@link ChipLayout}. Failed edits return the original layout.
 */
public final class ChipEditor {
    private ChipEditor() {
    }

    public static EditResult apply(ChipLayout layout, Tool tool, int x, int y, Rotation rotation, String pinName) {
        return apply(layout, tool, x, y, rotation, pinName, 0, PinType.INPUT);
    }

    public static EditResult apply(ChipLayout layout, Tool tool, int x, int y, Rotation rotation, String pinName, int metalLayer, PinType pinType) {
        if (!layout.inBounds(x, y)) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        return switch (tool) {
            case NMOS -> placeMosfet(layout, x, y, MosfetType.NMOS, rotation);
            case PMOS -> placeMosfet(layout, x, y, MosfetType.PMOS, rotation);
            case CONDUCTOR -> placeConductor(layout, metalLayer, x, y);
            case POLY -> placePoly(layout, x, y);
            case VIA -> placeVia(layout, metalLayer, x, y);
            case PIN -> placePin(layout, x, y, pinName, pinType);
            case MARKER -> placeMarker(layout, x, y, pinName);
            case ERASER -> erase(layout, x, y);
            case SELECT -> EditResult.unchanged(layout);
        };
    }

    public static EditResult placeMosfet(ChipLayout layout, int cx, int cy, MosfetType type, Rotation rotation) {
        List<Point> diffusion = MosfetGeometry.diffusionCells(cx, cy, rotation);
        List<Point> gate = MosfetGeometry.gateCells(cx, cy, rotation);
        for (Point point : diffusion) {
            if (!layout.inBounds(point.x(), point.y())) {
                return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
            }
        }
        for (Point point : gate) {
            if (!layout.inBounds(point.x(), point.y())) {
                return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
            }
        }
        for (Point point : diffusion) {
            Diffusion existing = layout.diffusion(point.x(), point.y());
            if (existing != Diffusion.NONE && existing != type.diffusion()) {
                return EditResult.rejected(layout, BlueprintMessages.DIFFUSION_CONFLICT);
            }
            if (layout.poly(point.x(), point.y())) {
                return EditResult.rejected(layout, BlueprintMessages.POLY_ON_DIFFUSION);
            }
        }
        ChipLayout copy = layout.copy();
        for (Point point : diffusion) {
            copy.setDiffusion(point.x(), point.y(), type.diffusion());
        }
        for (Point point : gate) {
            copy.setGate(point.x(), point.y(), true);
        }
        if (copy.equals(layout)) {
            return EditResult.unchanged(layout);
        }
        return EditResult.changed(copy);
    }

    public static EditResult placeConductor(ChipLayout layout, int x, int y) {
        return placeConductor(layout, 0, x, y);
    }

    public static EditResult placeConductor(ChipLayout layout, int layer, int x, int y) {
        if (!layout.inBounds(x, y) || layer < 0 || layer >= layout.metalLayers()) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        if (layout.metal(layer, x, y)) {
            return EditResult.unchanged(layout);
        }
        ChipLayout copy = layout.copy();
        copy.setMetal(layer, x, y, true);
        return EditResult.changed(copy);
    }

    public static EditResult traceConductor(ChipLayout layout, int x0, int y0, int x1, int y1) {
        return traceConductor(layout, 0, x0, y0, x1, y1);
    }

    public static EditResult traceConductor(ChipLayout layout, int layer, int x0, int y0, int x1, int y1) {
        if (!layout.inBounds(x0, y0) || !layout.inBounds(x1, y1) || layer < 0 || layer >= layout.metalLayers()) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        ChipLayout copy = layout.copy();
        List<Point> path = orthogonalLine(x0, y0, x1, y1);
        for (int i = 0; i < path.size(); i++) {
            Point point = path.get(i);
            copy.setMetal(layer, point.x(), point.y(), true);
            if (i > 0) {
                Point previous = path.get(i - 1);
                copy.linkMetal(layer, previous.x(), previous.y(), point.x(), point.y());
            }
        }
        if (copy.equals(layout)) {
            return EditResult.unchanged(layout);
        }
        return EditResult.changed(copy);
    }

    public static EditResult placePoly(ChipLayout layout, int x, int y) {
        if (!layout.inBounds(x, y)) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        if (layout.diffusion(x, y) != Diffusion.NONE) {
            return EditResult.rejected(layout, BlueprintMessages.POLY_ON_DIFFUSION);
        }
        if (layout.poly(x, y)) {
            return EditResult.unchanged(layout);
        }
        ChipLayout copy = layout.copy();
        copy.setPoly(x, y, true);
        return EditResult.changed(copy);
    }

    public static EditResult tracePoly(ChipLayout layout, int x0, int y0, int x1, int y1) {
        if (!layout.inBounds(x0, y0) || !layout.inBounds(x1, y1)) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        ChipLayout copy = layout.copy();
        List<Point> path = orthogonalLine(x0, y0, x1, y1);
        for (Point point : path) {
            if (copy.diffusion(point.x(), point.y()) != Diffusion.NONE) {
                return EditResult.rejected(layout, BlueprintMessages.POLY_ON_DIFFUSION);
            }
        }
        for (int i = 0; i < path.size(); i++) {
            Point point = path.get(i);
            copy.setPoly(point.x(), point.y(), true);
            if (i > 0) {
                Point previous = path.get(i - 1);
                copy.linkPoly(previous.x(), previous.y(), point.x(), point.y());
            }
        }
        if (copy.equals(layout)) {
            return EditResult.unchanged(layout);
        }
        return EditResult.changed(copy);
    }

    /** Via on {@code layer} places that metal and joins it to the layer below. */
    public static EditResult placeVia(ChipLayout layout, int layer, int x, int y) {
        if (!layout.inBounds(x, y) || layer < 0 || layer >= layout.metalLayers()) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        ChipLayout copy = layout.copy();
        copy.setMetal(layer, x, y, true);
        copy.setVia(layer, x, y, true);
        if (layer > 0) {
            copy.setMetal(layer - 1, x, y, true);
        }
        if (copy.equals(layout)) {
            return EditResult.unchanged(layout);
        }
        return EditResult.changed(copy);
    }

    public static EditResult placeSmartVia(ChipLayout layout, int x, int y) {
        return placeVia(layout, 0, x, y);
    }

    public static EditResult placePin(ChipLayout layout, int x, int y, String requestedName) {
        return placePin(layout, x, y, requestedName, PinType.INPUT);
    }

    public static EditResult placePin(ChipLayout layout, int x, int y, String requestedName, PinType type) {
        if (!layout.inBounds(x, y)) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        if (!layout.isBorder(x, y)) {
            return EditResult.rejected(layout, BlueprintMessages.PIN_BORDER);
        }
        Pin existing = layout.pin(x, y);
        int index = existing != null ? existing.index() : layout.nextPinIndex();
        String cleaned = BlueprintText.sanitize(requestedName, BlueprintText.PIN_NAME_LIMIT);
        if (cleaned.isEmpty()) {
            cleaned = existing != null ? existing.name() : "P" + index;
        }
        Pin pin = new Pin(x, y, index, cleaned, type == null ? PinType.INPUT : type);
        if (pin.equals(existing)) {
            return EditResult.unchanged(layout);
        }
        ChipLayout copy = layout.copy();
        copy.setPin(pin);
        return EditResult.changed(copy);
    }

    /**
     * Places the same informational label a library insert leaves when a pin misses the die edge.
     * Markers stay off the netlist.
     */
    public static EditResult placeMarker(ChipLayout layout, int x, int y, String requestedName) {
        if (!layout.inBounds(x, y)) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        if (layout.pin(x, y) != null) {
            return EditResult.unchanged(layout);
        }
        String cleaned = BlueprintText.sanitize(requestedName, BlueprintText.PIN_NAME_LIMIT);
        if (cleaned.isEmpty()) {
            PinMarker existing = layout.marker(x, y);
            cleaned = existing != null && !existing.name().isBlank() ? existing.name() : "T";
        }
        PinMarker marker = new PinMarker(x, y, cleaned);
        if (marker.equals(layout.marker(x, y))) {
            return EditResult.unchanged(layout);
        }
        ChipLayout copy = layout.copy();
        copy.setMarker(marker);
        return EditResult.changed(copy);
    }

    public static EditResult erase(ChipLayout layout, int x, int y) {
        return eraseTop(layout, x, y, LayerVisibility.allVisible(layout.metalLayers()));
    }

    /**
     * Removes only the topmost visible layer in the cell.
     * Order: via, highest metal, …, metal 1, poly, gate, diffusion, pin.
     */
    public static EditResult eraseTop(ChipLayout layout, int x, int y, LayerVisibility visibility) {
        if (!layout.inBounds(x, y)) {
            return EditResult.rejected(layout, BlueprintMessages.OUT_OF_BOUNDS);
        }
        ChipLayout copy = layout.copy();
        if (visibility.via()) {
            for (int layer = copy.metalLayers() - 1; layer >= 0; layer--) {
                if (copy.via(layer, x, y) && visibility.metalVisible(layer)) {
                    copy.setVia(layer, x, y, false);
                    return EditResult.changed(copy);
                }
            }
        }
        for (int layer = copy.metalLayers() - 1; layer >= 0; layer--) {
            if (visibility.metalVisible(layer) && copy.metal(layer, x, y)) {
                copy.setMetal(layer, x, y, false);
                copy.setVia(layer, x, y, false);
                return EditResult.changed(copy);
            }
        }
        if (visibility.poly() && copy.poly(x, y)) {
            copy.setPoly(x, y, false);
            return EditResult.changed(copy);
        }
        if (visibility.gate() && copy.gate(x, y)) {
            copy.setGate(x, y, false);
            return EditResult.changed(copy);
        }
        if (visibility.diffusion() && copy.diffusion(x, y) != Diffusion.NONE) {
            copy.setDiffusion(x, y, Diffusion.NONE);
            return EditResult.changed(copy);
        }
        if (copy.pin(x, y) != null) {
            copy.clearPin(x, y);
            return EditResult.changed(copy);
        }
        if (copy.marker(x, y) != null) {
            copy.clearMarker(x, y);
            return EditResult.changed(copy);
        }
        return EditResult.unchanged(layout);
    }

    /** Clears every layer inside the inclusive rectangle. */
    public static EditResult clearRegion(ChipLayout layout, int x0, int y0, int x1, int y1) {
        int left = Math.max(0, Math.min(x0, x1));
        int right = Math.min(layout.size() - 1, Math.max(x0, x1));
        int top = Math.max(0, Math.min(y0, y1));
        int bottom = Math.min(layout.size() - 1, Math.max(y0, y1));
        ChipLayout copy = layout.copy();
        boolean changed = false;
        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                if (!copy.isEmpty(x, y)) {
                    copy.erase(x, y);
                    changed = true;
                }
            }
        }
        return changed ? EditResult.changed(copy) : EditResult.unchanged(layout);
    }

    public static EditResult addMetalLayer(ChipLayout layout) {
        if (layout.metalLayers() >= ChipLayout.MAX_METAL_LAYERS) {
            return EditResult.unchanged(layout);
        }
        ChipLayout copy = layout.copy();
        copy.setMetalLayers(copy.metalLayers() + 1);
        return EditResult.changed(copy);
    }

    public static EditResult removeMetalLayer(ChipLayout layout, boolean confirm) {
        if (layout.metalLayers() <= 1) {
            return EditResult.unchanged(layout);
        }
        int top = layout.metalLayers() - 1;
        if (!layout.metalLayerEmpty(top) && !confirm) {
            return EditResult.rejected(layout, BlueprintMessages.LAYER_NOT_EMPTY);
        }
        ChipLayout copy = layout.copy();
        copy.setMetalLayers(top);
        return EditResult.changed(copy);
    }

    public static List<Point> line(int x0, int y0, int x1, int y1) {
        return orthogonalLine(x0, y0, x1, y1);
    }

    public static List<Point> orthogonalLine(int x0, int y0, int x1, int y1) {
        List<Point> points = new ArrayList<>();
        int x = x0;
        int y = y0;
        points.add(new Point(x, y));
        int sx = Integer.compare(x1, x0);
        while (x != x1) {
            x += sx;
            points.add(new Point(x, y));
        }
        int sy = Integer.compare(y1, y0);
        while (y != y1) {
            y += sy;
            points.add(new Point(x, y));
        }
        return points;
    }
}
