package com.computerworks.blueprint;

import java.util.List;

public final class ChipNetlist {
    private final List<Transistor> transistors;
    private final List<ConnectedPin> pins;
    private final List<DrcWarning> warnings;
    private final int netCount;
    private final int metalLayers;
    private final int size;
    private final int[] nets;

    ChipNetlist(List<Transistor> transistors, List<ConnectedPin> pins, List<DrcWarning> warnings, int netCount, int metalLayers, int size, int[] nets) {
        this.transistors = List.copyOf(transistors);
        this.pins = List.copyOf(pins);
        this.warnings = List.copyOf(warnings);
        this.netCount = netCount;
        this.metalLayers = metalLayers;
        this.size = size;
        this.nets = nets;
    }

    public List<Transistor> transistors() {
        return transistors;
    }

    public List<ConnectedPin> pins() {
        return pins;
    }

    public List<DrcWarning> warnings() {
        return warnings;
    }

    public int netCount() {
        return netCount;
    }

    public int nmosCount() {
        return count(MosfetType.NMOS);
    }

    public int pmosCount() {
        return count(MosfetType.PMOS);
    }

    public int pinCount() {
        return pins.size();
    }

    public int netAt(ConductorLayer layer, int x, int y) {
        if (layer == ConductorLayer.METAL) {
            return netAtMetal(0, x, y);
        }
        return netAtIndex(layer.ordinal(), x, y);
    }

    public int netAtMetal(int layer, int x, int y) {
        if (layer < 0 || layer >= metalLayers) {
            return -1;
        }
        return netAtIndex(3 + layer, x, y);
    }

    public boolean hasWarning(DrcCode code) {
        for (DrcWarning warning : warnings) {
            if (warning.code() == code) {
                return true;
            }
        }
        return false;
    }

    public boolean hasWarningAt(DrcCode code, int x, int y) {
        for (DrcWarning warning : warnings) {
            if (warning.code() == code && warning.x() == x && warning.y() == y) {
                return true;
            }
        }
        return false;
    }

    private int netAtIndex(int layer, int x, int y) {
        if (x < 0 || y < 0 || x >= size || y >= size) {
            return -1;
        }
        return nets[layer * size * size + x + y * size];
    }

    private int count(MosfetType type) {
        int count = 0;
        for (Transistor transistor : transistors) {
            if (transistor.type() == type) {
                count++;
            }
        }
        return count;
    }
}
