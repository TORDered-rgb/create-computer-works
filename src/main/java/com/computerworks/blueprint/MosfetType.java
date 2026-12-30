package com.computerworks.blueprint;

public enum MosfetType {
    NMOS(Diffusion.N),
    PMOS(Diffusion.P);

    private final Diffusion diffusion;

    MosfetType(Diffusion diffusion) {
        this.diffusion = diffusion;
    }

    public Diffusion diffusion() {
        return diffusion;
    }
}
