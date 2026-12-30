package com.computerworks.blueprint;

/**
 * External pin painted on the canvas border. {@code index} is stable for the life of the pin;
 * {@code name} is the label shown on the blueprint.
 */
public record Pin(int x, int y, int index, String name, PinType type) {
    public Pin {
        if (index < 0) {
            throw new IllegalArgumentException("pin index");
        }
        name = name == null ? "" : name;
        type = type == null ? PinType.INPUT : type;
    }

    public Pin(int x, int y, int index, String name) {
        this(x, y, index, name, PinType.INPUT);
    }

    public Pin withType(PinType type) {
        return new Pin(x, y, index, name, type);
    }

    public Pin withName(String name) {
        return new Pin(x, y, index, name, type);
    }
}
