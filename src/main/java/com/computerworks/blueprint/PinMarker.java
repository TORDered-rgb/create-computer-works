package com.computerworks.blueprint;

/**
 * Informational label left where a library pin did not land on the die edge.
 * Markers are drawn for the player and ignored by compile, netlist, and simulation.
 */
public record PinMarker(int x, int y, String name) {
    public PinMarker {
        name = name == null ? "" : name;
    }
}
