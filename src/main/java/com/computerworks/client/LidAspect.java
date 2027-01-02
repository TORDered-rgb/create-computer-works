package com.computerworks.client;

/**
 * Top face of the DIP body in the 3D component model. Model units are sixteenths of a block.
 * X runs across the package, pin 1 on the left. Z runs along the pins, pin 1 at the low-Z end.
 * The Pins-tab diagram stretches to the window and is not the lid shape.
 */
public final class LidAspect {
    public static final float BODY_MIN = 0.4f;
    public static final float BODY_MAX_X = 3.6f;

    private LidAspect() {
    }

    public static float width() {
        return BODY_MAX_X - BODY_MIN;
    }

    public static float length(int pins) {
        return Math.max(0.2f, pins / 2f - BODY_MIN * 2f);
    }

    public static float bodyMaxZ(int pins) {
        return BODY_MIN + length(pins);
    }

    /** Fit the 3D lid into the preview area without changing its aspect ratio. */
    public static int[] preview(int areaLeft, int areaTop, int areaRight, int areaBottom, int pins) {
        int areaW = Math.max(8, areaRight - areaLeft);
        int areaH = Math.max(8, areaBottom - areaTop);
        float aspect = width() / length(pins);
        int lidW = areaW;
        int lidH = Math.max(4, Math.round(lidW / aspect));
        if (lidH > areaH) {
            lidH = areaH;
            lidW = Math.max(4, Math.round(lidH * aspect));
        }
        int left = areaLeft + (areaW - lidW) / 2;
        int top = areaTop + (areaH - lidH) / 2;
        return new int[] {left, top, left + lidW, top + lidH};
    }
}
