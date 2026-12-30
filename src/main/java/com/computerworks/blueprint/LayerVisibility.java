package com.computerworks.blueprint;

/** Which drafting layers the eraser is allowed to peel. Hidden layers stay untouched. */
public record LayerVisibility(boolean diffusion, boolean gate, boolean poly, boolean via, boolean[] metal) {
    public LayerVisibility {
        metal = metal == null ? new boolean[] {true} : metal.clone();
    }

    public static LayerVisibility allVisible(int metalLayers) {
        boolean[] metal = new boolean[metalLayers];
        java.util.Arrays.fill(metal, true);
        return new LayerVisibility(true, true, true, true, metal);
    }

    public boolean metalVisible(int layer) {
        return layer >= 0 && layer < metal.length && metal[layer];
    }
}
