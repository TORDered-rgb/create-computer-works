package com.computerworks.blueprint;

/** Packaging progress for one unfinished DIP. Pins are added one at a time. */
public record PackageJob(int pinsAttached, int pinsRequired) {
    public PackageJob {
        if (pinsRequired < 0) {
            pinsRequired = 0;
        }
        if (pinsAttached < 0) {
            pinsAttached = 0;
        }
        if (pinsAttached > pinsRequired) {
            pinsAttached = pinsRequired;
        }
    }

    public static PackageJob start(int packagePins) {
        return new PackageJob(0, DipPackage.validSize(packagePins) ? packagePins : 0);
    }

    public boolean canAddPin() {
        return pinsRequired > 0 && pinsAttached < pinsRequired;
    }

    public PackageJob addPin() {
        if (!canAddPin()) {
            return this;
        }
        return new PackageJob(pinsAttached + 1, pinsRequired);
    }

    public boolean readyForLid() {
        return pinsRequired > 0 && pinsAttached == pinsRequired;
    }
}
