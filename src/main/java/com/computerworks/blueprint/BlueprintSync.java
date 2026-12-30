package com.computerworks.blueprint;

import java.util.Arrays;

/**
 * Keeps a local canvas edit until the blueprint slot echoes the same bytes.
 *
 * <p>The slot still holds the previous blueprint for a few frames after a click.
 * Treating that unchanged slot as confirmation would clear the edit, and the next
 * sync would copy the old slot back over the canvas.
 */
public final class BlueprintSync {
    private boolean dirty;
    private String name = "";
    private byte[] layout = ChipLayout.empty().toBytes();

    public void acceptSlot(String name, byte[] layout) {
        this.name = name == null ? "" : name;
        this.layout = layout.clone();
        this.dirty = false;
    }

    public void markEdited(String name, byte[] layout) {
        this.name = name == null ? "" : name;
        this.layout = layout.clone();
        this.dirty = true;
    }

    public boolean dirty() {
        return dirty;
    }

    public String name() {
        return name;
    }

    public byte[] layout() {
        return layout.clone();
    }

    /**
     * Observes the blueprint currently in the slot.
     *
     * @return {@code true} when the slot differs from the local canvas and the canvas should be reloaded
     */
    public boolean slotShouldReplaceLocal(String slotName, byte[] slotLayout) {
        String remoteName = slotName == null ? "" : slotName;
        if (dirty) {
            if (remoteName.equals(name) && Arrays.equals(slotLayout, layout)) {
                dirty = false;
            }
            return false;
        }
        return !remoteName.equals(name) || !Arrays.equals(slotLayout, layout);
    }
}
