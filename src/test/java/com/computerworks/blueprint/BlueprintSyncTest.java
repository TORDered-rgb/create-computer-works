package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlueprintSyncTest {
    @Test
    void staleEmptySlotDoesNotWipeAFreshMosfetBeforeTheServerEcho() {
        BlueprintSync sync = new BlueprintSync();
        byte[] empty = ChipLayout.empty().toBytes();
        sync.acceptSlot("", empty);

        ChipLayout edited = BlueprintTestKit.stamp(ChipLayout.empty(), 8, 8, MosfetType.PMOS, Rotation.HORIZONTAL);
        byte[] editedBytes = edited.toBytes();
        sync.markEdited("", editedBytes);

        assertFalse(sync.slotShouldReplaceLocal("", empty));
        assertTrue(sync.dirty());
        assertArrayEquals(editedBytes, sync.layout());

        assertFalse(sync.slotShouldReplaceLocal("", empty));
        assertTrue(sync.dirty());

        assertFalse(sync.slotShouldReplaceLocal("", editedBytes));
        assertFalse(sync.dirty());
        assertFalse(sync.slotShouldReplaceLocal("", editedBytes));
    }

    @Test
    void slotUpdateReplacesTheCanvasOnlyAfterTheLocalEditIsAcknowledged() {
        BlueprintSync sync = new BlueprintSync();
        sync.acceptSlot("Инвертор", ChipLayout.empty().toBytes());

        ChipLayout later = BlueprintTestKit.stamp(ChipLayout.empty(), 10, 10, MosfetType.NMOS, Rotation.VERTICAL);
        assertTrue(sync.slotShouldReplaceLocal("Инвертор", later.toBytes()));
    }
}
