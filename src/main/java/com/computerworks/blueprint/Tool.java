package com.computerworks.blueprint;

public enum Tool {
    NMOS,
    PMOS,
    CONDUCTOR,
    POLY,
    VIA,
    PIN,
    MARKER,
    ERASER,
    SELECT;

    public boolean drags() {
        return this == CONDUCTOR || this == POLY || this == VIA || this == ERASER || this == SELECT;
    }
}
