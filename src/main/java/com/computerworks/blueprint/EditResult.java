package com.computerworks.blueprint;

/**
 * Result of a canvas edit. On failure {@code layout} is the input instance, unchanged.
 */
public record EditResult(ChipLayout layout, boolean applied, String messageKey) {
    public static EditResult unchanged(ChipLayout layout) {
        return new EditResult(layout, false, null);
    }

    public static EditResult changed(ChipLayout layout) {
        return new EditResult(layout, true, null);
    }

    public static EditResult rejected(ChipLayout layout, String messageKey) {
        return new EditResult(layout, false, messageKey);
    }
}
