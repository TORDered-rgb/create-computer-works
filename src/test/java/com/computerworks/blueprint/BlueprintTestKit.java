package com.computerworks.blueprint;

final class BlueprintTestKit {
    private BlueprintTestKit() {
    }

    static ChipLayout stamp(ChipLayout layout, int x, int y, MosfetType type, Rotation rotation) {
        EditResult result = ChipEditor.placeMosfet(layout, x, y, type, rotation);
        if (result.messageKey() != null) {
            throw new AssertionError("placement failed: " + result.messageKey());
        }
        return result.layout();
    }

    static Transistor transistor(ChipNetlist netlist, int x, int y) {
        return netlist.transistors().stream()
                .filter(transistor -> transistor.x() == x && transistor.y() == y)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no transistor at " + x + "," + y + ": " + netlist.transistors()));
    }

    static int pinNet(ChipNetlist netlist, String name) {
        return netlist.pins().stream()
                .filter(pin -> pin.pin().name().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("missing pin " + name))
                .netId();
    }

    static ChipLayout paintMetal(ChipLayout layout, int x, int y) {
        EditResult result = ChipEditor.placeConductor(layout, x, y);
        if (!result.applied() && result.messageKey() != null) {
            throw new AssertionError(result.messageKey());
        }
        return result.layout();
    }

    static ChipLayout wire(ChipLayout layout, int x0, int y0, int x1, int y1) {
        EditResult result = ChipEditor.traceConductor(layout, x0, y0, x1, y1);
        if (!result.applied() && result.messageKey() != null) {
            throw new AssertionError(result.messageKey());
        }
        return result.layout();
    }

    static ChipLayout via(ChipLayout layout, int x, int y) {
        EditResult result = ChipEditor.placeSmartVia(layout, x, y);
        if (!result.applied() && result.messageKey() != null) {
            throw new AssertionError(result.messageKey());
        }
        return result.layout();
    }
}
