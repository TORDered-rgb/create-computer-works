package com.computerworks.blueprint;

/**
 * One detected MOSFET. Terminal A is the left or upper diffusion node, terminal B the right or
 * lower one. Net ids are only meaningful inside the {@link ChipNetlist} that produced them.
 * A missing terminal is {@code -1}.
 */
public record Transistor(
        MosfetType type,
        int x,
        int y,
        ChannelAxis axis,
        int terminalA,
        int terminalB,
        int gateNet
) {
}
