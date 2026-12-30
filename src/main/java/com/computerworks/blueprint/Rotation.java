package com.computerworks.blueprint;

/**
 * Channel direction. {@link #HORIZONTAL} runs diffusion left-right with a vertical poly gate.
 * {@link #VERTICAL} runs diffusion up-down with a horizontal poly gate.
 */
public enum Rotation {
    HORIZONTAL,
    VERTICAL;

    public Rotation toggle() {
        return this == HORIZONTAL ? VERTICAL : HORIZONTAL;
    }
}
