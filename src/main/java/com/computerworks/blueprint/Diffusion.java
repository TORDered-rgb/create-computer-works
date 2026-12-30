package com.computerworks.blueprint;

/**
 * Dopant on the diffusion layer. N and P cannot share a cell.
 */
public enum Diffusion {
    NONE(0),
    N(1),
    P(2);

    private final int id;

    Diffusion(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    public static Diffusion byId(int id) {
        return switch (id) {
            case 0 -> NONE;
            case 1 -> N;
            case 2 -> P;
            default -> throw new IllegalArgumentException("unknown diffusion id " + id);
        };
    }
}
