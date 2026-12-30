package com.computerworks.blueprint;

import java.util.Arrays;
import java.util.Objects;

/** Blueprint pin index to DIP package pin. Package pin 0 means unassigned. */
public final class DipPinMap {
    private static final DipPinMap EMPTY = new DipPinMap(new int[0]);

    private final int[] packagePins;

    private DipPinMap(int[] packagePins) {
        this.packagePins = packagePins;
    }

    public static DipPinMap empty() {
        return EMPTY;
    }

    public int packagePin(int pinIndex) {
        if (pinIndex < 0 || pinIndex >= packagePins.length) {
            return 0;
        }
        return packagePins[pinIndex];
    }

    public DipPinMap with(int pinIndex, int packagePin) {
        if (pinIndex < 0 || pinIndex > 512) {
            throw new IllegalArgumentException("pin index " + pinIndex);
        }
        if (packagePin != 0 && !DipPackage.validPin(packagePin)) {
            throw new IllegalArgumentException("package pin " + packagePin);
        }
        int size = Math.max(packagePins.length, pinIndex + 1);
        int[] next = Arrays.copyOf(packagePins, size);
        next[pinIndex] = packagePin;
        return new DipPinMap(next);
    }

    public boolean isEmpty() {
        for (int pin : packagePins) {
            if (pin != 0) {
                return false;
            }
        }
        return true;
    }

    int[] raw() {
        return packagePins.clone();
    }

    static DipPinMap ofRaw(int[] packagePins) {
        return packagePins.length == 0 ? EMPTY : new DipPinMap(packagePins);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof DipPinMap other && Arrays.equals(packagePins, other.packagePins);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(packagePins);
    }

    @Override
    public String toString() {
        return Objects.toString(Arrays.toString(packagePins));
    }
}
