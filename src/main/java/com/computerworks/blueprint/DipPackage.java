package com.computerworks.blueprint;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * DIP packages from 2 to 28 pins, even sizes only.
 *
 * <p>Power Grid circuit boards are a 16×16 pad grid, so DIP-28 is the largest package that fits.
 * VCC is the last pin and GND is pin N/2. {@link #PINS}, {@link #VCC_PIN}, and {@link #GND_PIN}
 * stay the DIP-28 values so chips compiled before package selection still mount.
 */
public final class DipPackage {
    public static final int MAX_PINS = 28;
    public static final int PINS = 28;
    public static final int VCC_PIN = 28;
    public static final int GND_PIN = 14;
    public static final int FOOTPRINT_WIDTH = 4;
    public static final int FOOTPRINT_HEIGHT = 14;

    private DipPackage() {
    }

    public static boolean validSize(int pins) {
        return pins >= 2 && pins <= MAX_PINS && (pins & 1) == 0;
    }

    public static int vccPin(int pins) {
        return pins;
    }

    public static int gndPin(int pins) {
        return pins / 2;
    }

    public static int footprintHeight(int pins) {
        return pins / 2;
    }

    public static boolean isSupplyPin(int packagePin) {
        return isSupplyPin(PINS, packagePin);
    }

    public static boolean isSupplyPin(int pins, int packagePin) {
        return packagePin == vccPin(pins) || packagePin == gndPin(pins);
    }

    public static boolean validPin(int packagePin) {
        return validPin(PINS, packagePin);
    }

    public static boolean validPin(int pins, int packagePin) {
        return packagePin >= 1 && packagePin <= pins;
    }

    public static int signalCount(ChipLayout layout) {
        int count = 0;
        for (Pin pin : layout.pins()) {
            if (pin.type() != PinType.CONSTANT_0 && pin.type() != PinType.CONSTANT_1) {
                count++;
            }
        }
        return count;
    }

    /** Smallest even package that leaves one pin for every signal plus VCC and GND. */
    public static int smallestFit(ChipLayout layout) {
        int needed = signalCount(layout) + 2;
        int pins = Math.max(2, needed);
        if ((pins & 1) != 0) {
            pins++;
        }
        return Math.min(MAX_PINS, pins);
    }

    public static int resolvedSize(ChipLayout layout) {
        int size = layout.packagePins();
        if (!validSize(size)) {
            size = smallestFit(layout);
        }
        int highest = 0;
        for (Pin pin : layout.pins()) {
            highest = Math.max(highest, layout.dipPinMap().packagePin(pin.index()));
        }
        if (highest > size) {
            int bumped = (highest & 1) == 0 ? highest : highest + 1;
            size = Math.min(MAX_PINS, Math.max(size, bumped));
        }
        int smallest = smallestFit(layout);
        if (size < smallest) {
            size = smallest;
        }
        return size;
    }

    public static DipPinMap autoAssign(ChipLayout layout) {
        return autoAssign(layout, PINS);
    }

    /**
     * Default map: constant 1 to VCC, constant 0 to GND, every other pin to the next free
     * signal pin in blueprint pin-index order.
     */
    public static DipPinMap autoAssign(ChipLayout layout, int pins) {
        DipPinMap map = DipPinMap.empty();
        List<Pin> ordered = new ArrayList<>(layout.pins());
        ordered.sort(Comparator.comparingInt(Pin::index));
        int next = 1;
        for (Pin pin : ordered) {
            if (pin.type() == PinType.CONSTANT_1) {
                map = map.with(pin.index(), vccPin(pins));
            } else if (pin.type() == PinType.CONSTANT_0) {
                map = map.with(pin.index(), gndPin(pins));
            } else {
                while (next <= pins && isSupplyPin(pins, next)) {
                    next++;
                }
                if (next > pins) {
                    map = map.with(pin.index(), 0);
                } else {
                    map = map.with(pin.index(), next);
                    next++;
                }
            }
        }
        return map;
    }

    public static DipPinMap resolved(ChipLayout layout) {
        return repair(layout);
    }

    /**
     * Rebuild a legal map. Constant 1 stays on VCC and constant 0 stays on GND.
     * A signal keeps its stored package pin only when that pin is free and is not a supply.
     * Everything else takes the next free signal pin. Duplicate assignments are dropped.
     */
    public static DipPinMap repair(ChipLayout layout) {
        int pins = resolvedSize(layout);
        DipPinMap stored = layout.dipPinMap();
        DipPinMap auto = autoAssign(layout, pins);
        if (stored.isEmpty()) {
            return auto;
        }
        DipPinMap repaired = DipPinMap.empty();
        Set<Integer> used = new HashSet<>();
        List<Pin> ordered = new ArrayList<>(layout.pins());
        ordered.sort(Comparator.comparingInt(Pin::index));
        List<Pin> pending = new ArrayList<>();
        for (Pin pin : ordered) {
            if (pin.type() == PinType.CONSTANT_1) {
                repaired = repaired.with(pin.index(), vccPin(pins));
            } else if (pin.type() == PinType.CONSTANT_0) {
                repaired = repaired.with(pin.index(), gndPin(pins));
            } else {
                int assigned = stored.packagePin(pin.index());
                if (assigned == 0) {
                    assigned = auto.packagePin(pin.index());
                }
                if (validPin(pins, assigned) && !isSupplyPin(pins, assigned) && used.add(assigned)) {
                    repaired = repaired.with(pin.index(), assigned);
                } else {
                    pending.add(pin);
                }
            }
        }
        int next = 1;
        for (Pin pin : pending) {
            while (next <= pins && (isSupplyPin(pins, next) || used.contains(next))) {
                next++;
            }
            if (next > pins) {
                repaired = repaired.with(pin.index(), 0);
            } else {
                repaired = repaired.with(pin.index(), next);
                used.add(next);
                next++;
            }
        }
        return repaired;
    }

    public static String validate(ChipLayout layout, DipPinMap map) {
        int pins = resolvedSize(layout);
        int highest = 0;
        for (Pin pin : layout.pins()) {
            highest = Math.max(highest, map.packagePin(pin.index()));
        }
        if (highest > pins) {
            int bumped = (highest & 1) == 0 ? highest : highest + 1;
            pins = Math.min(MAX_PINS, Math.max(pins, bumped));
        }
        return validate(layout, map, pins);
    }

    /** @return a message key, or null when the map can be compiled */
    public static String validate(ChipLayout layout, DipPinMap map, int pins) {
        if (!validSize(pins)) {
            return "message.computerworks.compile_invalid";
        }
        boolean vcc = false;
        boolean gnd = false;
        Set<Integer> signalPins = new HashSet<>();
        Map<Integer, PinType> claimed = new HashMap<>();
        for (Pin pin : layout.pins()) {
            int packagePin = map.packagePin(pin.index());
            if (!validPin(pins, packagePin)) {
                return "message.computerworks.compile_unmapped";
            }
            if (pin.type() == PinType.CONSTANT_1) {
                if (packagePin != vccPin(pins)) {
                    return "message.computerworks.compile_supply_map";
                }
                vcc = true;
            } else if (pin.type() == PinType.CONSTANT_0) {
                if (packagePin != gndPin(pins)) {
                    return "message.computerworks.compile_supply_map";
                }
                gnd = true;
            } else {
                if (isSupplyPin(pins, packagePin)) {
                    return "message.computerworks.compile_supply_map";
                }
                if (!signalPins.add(packagePin)) {
                    return "message.computerworks.compile_pin_conflict";
                }
            }
            claimed.put(pin.index(), pin.type());
        }
        if (!vcc || !gnd) {
            return "message.computerworks.compile_supply";
        }
        if (layout.pins().isEmpty()) {
            return "message.computerworks.compile_invalid";
        }
        return null;
    }
}
