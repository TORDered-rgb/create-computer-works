package com.computerworks.blueprint;

/**
 * One polished wafer. Exposure marks a single die site. The saw then cuts that
 * one die and leaves the remaining area unexposed.
 */
public record WaferStock(int remainingHundredths, boolean exposed, int exposedSize) {
    public WaferStock {
        if (remainingHundredths < 0) {
            remainingHundredths = 0;
        }
        if (!exposed) {
            exposedSize = 0;
        }
    }

    public static WaferStock fresh() {
        return new WaferStock(DieArea.WAFER_HUNDREDTHS, false, 0);
    }

    public boolean canExpose(int dieSize) {
        int area = DieArea.hundredths(dieSize);
        return !exposed && area > 0 && remainingHundredths >= area;
    }

    public WaferStock expose(int dieSize) {
        if (!canExpose(dieSize)) {
            return this;
        }
        return new WaferStock(remainingHundredths, true, dieSize);
    }

    public boolean canCut() {
        int area = DieArea.hundredths(exposedSize);
        return exposed && area > 0 && remainingHundredths >= area;
    }

    public Cut cut() {
        if (!canCut()) {
            return new Cut(this, 0);
        }
        int area = DieArea.hundredths(exposedSize);
        return new Cut(new WaferStock(remainingHundredths - area, false, 0), exposedSize);
    }

    public record Cut(WaferStock remainder, int dieSize) {
        public boolean cut() {
            return dieSize > 0;
        }
    }
}
