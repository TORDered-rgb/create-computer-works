package com.computerworks.blueprint;

import java.util.Locale;

/** Display helpers that stay free of Minecraft so tests can check them. */
public final class ChipText {
    private ChipText() {
    }

    /** Two decimals, and never a signed zero such as {@code -0.00}. */
    public static String volts(float value) {
        if (!Float.isFinite(value) || Math.abs(value) < 0.005f) {
            return "0.00";
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }

    public static String state(LogicState state) {
        return state == null ? LogicState.Z.symbol() : state.symbol();
    }

    /** Short pad label. Supplies stay VCC and GND; every other mapped pin uses its blueprint name. */
    public static String padLabel(int packagePin, int pins, String pinName, boolean supply) {
        if (supply) {
            return packagePin == DipPackage.vccPin(pins) ? "VCC" : "GND";
        }
        if (pinName == null || pinName.isBlank()) {
            return Integer.toString(packagePin);
        }
        String trimmed = pinName.trim();
        return trimmed.length() <= 4 ? trimmed : trimmed.substring(0, 4);
    }
}
