package com.computerworks.blueprint;

public enum PinType {
    INPUT,
    OUTPUT,
    CONSTANT_0,
    CONSTANT_1;

    public PinType next() {
        return switch (this) {
            case INPUT -> OUTPUT;
            case OUTPUT -> CONSTANT_0;
            case CONSTANT_0 -> CONSTANT_1;
            case CONSTANT_1 -> INPUT;
        };
    }

    public String id() {
        return name().toLowerCase();
    }

    public static PinType byId(int id) {
        PinType[] values = values();
        if (id < 0 || id >= values.length) {
            throw new IllegalArgumentException("bad pin type " + id);
        }
        return values[id];
    }
}
