package com.computerworks.blueprint;

/**
 * DIP pin reassignment. Click a mapped signal pin to select it, then click a second
 * package pin: swap if that pin already holds a signal, move if it is empty.
 * VCC and GND stay fixed.
 */
public final class DipPinEdit {
    private DipPinEdit() {
    }

    public record Outcome(DipPinMap map, int selectedPackagePin, boolean changed) {
    }

    public static Outcome click(ChipLayout layout, DipPinMap map, int selectedPackagePin, int packagePin, int pins) {
        if (layout == null || map == null || !DipPackage.validPin(pins, packagePin)) {
            return new Outcome(map, selectedPackagePin, false);
        }
        if (DipPackage.isSupplyPin(pins, packagePin)) {
            return new Outcome(map, selectedPackagePin, false);
        }
        int clicked = signalIndex(layout, map, packagePin);
        if (selectedPackagePin == 0) {
            if (clicked < 0) {
                return new Outcome(map, 0, false);
            }
            return new Outcome(map, packagePin, false);
        }
        if (selectedPackagePin == packagePin) {
            return new Outcome(map, 0, false);
        }
        int selected = signalIndex(layout, map, selectedPackagePin);
        if (selected < 0) {
            if (clicked < 0) {
                return new Outcome(map, 0, false);
            }
            return new Outcome(map, packagePin, false);
        }
        if (clicked < 0) {
            DipPinMap moved = map.with(selected, packagePin);
            return new Outcome(moved, 0, true);
        }
        int clickedPin = map.packagePin(clicked);
        DipPinMap swapped = map.with(selected, clickedPin).with(clicked, selectedPackagePin);
        return new Outcome(swapped, 0, true);
    }

    public static int signalIndex(ChipLayout layout, DipPinMap map, int packagePin) {
        for (Pin pin : layout.pins()) {
            if (pin.type() == PinType.CONSTANT_0 || pin.type() == PinType.CONSTANT_1) {
                continue;
            }
            if (map.packagePin(pin.index()) == packagePin) {
                return pin.index();
            }
        }
        return -1;
    }
}
