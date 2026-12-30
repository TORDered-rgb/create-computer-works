package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SerializationTest {
    @Test
    void emptyLayoutRoundTrips() {
        ChipLayout empty = ChipLayout.empty();
        assertEquals(empty, ChipLayout.fromBytes(empty.toBytes()));
        assertEquals(empty, ChipLayout.fromBase64(empty.toBase64()));
    }

    @Test
    void complexBlueprintRoundTripsNameLayersPinsAndNets() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 10, 10, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 12, 10, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 10, 14, MosfetType.PMOS, Rotation.VERTICAL);
        layout.setMetal(4, 4, true);
        layout.setMetal(5, 4, true);
        layout.linkMetal(4, 4, 5, 4);
        layout.setVia(4, 4, true);
        layout.setContactDiff(9, 10, true);
        layout.setMetal(9, 10, true);
        layout.setContactGate(10, 9, true);
        layout.setPin(new Pin(0, 10, 1, "A"));
        layout.setPin(new Pin(31, 10, 2, "Выход"));

        BlueprintFile file = new BlueprintFile("Инвертор №1", layout);
        BlueprintFile restored = BlueprintFile.fromBytes(file.toBytes());
        assertEquals(file, restored);
        assertEquals("Инвертор №1", restored.name());
        assertEquals(layout, restored.layout());
        assertEquals(layout, ChipLayout.fromBase64(layout.toBase64()));

        ChipNetlist before = ChipNetlistAnalyzer.analyze(layout);
        ChipNetlist after = ChipNetlistAnalyzer.analyze(restored.layout());
        assertEquals(before.nmosCount(), after.nmosCount());
        assertEquals(before.pmosCount(), after.pmosCount());
        assertEquals(before.pinCount(), after.pinCount());
        assertEquals(before.netCount(), after.netCount());
        assertEquals(2, after.nmosCount());
        assertEquals(1, after.pmosCount());
        assertEquals("Выход", restored.layout().pin(31, 10).name());
        assertTrue(restored.layout().via(4, 4));
        assertTrue(restored.layout().contactDiff(9, 10));
        assertTrue(restored.layout().contactGate(10, 9));
    }

    @Test
    void copyIsIndependentAndCorruptBytesAreRejected() {
        ChipLayout layout = BlueprintTestKit.stamp(ChipLayout.empty(), 4, 4, MosfetType.PMOS, Rotation.HORIZONTAL);
        ChipLayout copy = layout.copy();
        copy.setMetal(1, 1, true);
        assertNotEquals(layout, copy);
        assertEquals(Diffusion.P, layout.diffusion(4, 4));

        byte[] bytes = layout.toBytes();
        bytes[0] ^= 0x01;
        assertThrows(IllegalArgumentException.class, () -> ChipLayout.fromBytes(bytes));

        byte[] file = new BlueprintFile("bad", layout).toBytes();
        file[0] ^= 0x01;
        assertThrows(IllegalArgumentException.class, () -> BlueprintFile.fromBytes(file));
    }
}
