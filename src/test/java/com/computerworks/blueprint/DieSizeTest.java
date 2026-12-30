package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class DieSizeTest {
    @Test
    void defaultAndLegacyLayoutsAreThirtyTwo() throws Exception {
        assertEquals(32, ChipLayout.empty().size());
        ChipLayout legacy = ChipLayout.fromBytes(legacyV5());
        assertEquals(32, legacy.size());
        assertTrue(legacy.metal(0, 3, 8));
        assertEquals(32, ChipLayout.fromBase64(Base64.getEncoder().encodeToString(legacyV5())).size());
    }

    @Test
    void everyPresetRoundTripsAndKeepsACornerPin() {
        for (int size : ChipLayout.DIE_SIZES) {
            ChipLayout layout = ChipLayout.empty(size);
            layout.setMetalLayers(8);
            layout.setMetal(7, 1, 1, true);
            layout.setPin(new Pin(size - 1, 2, 1, "OUT", PinType.OUTPUT));
            ChipLayout restored = ChipLayout.fromBytes(layout.toBytes());
            assertEquals(size, restored.size());
            assertEquals(8, restored.metalLayers());
            assertTrue(restored.metal(7, 1, 1));
            assertEquals("OUT", restored.pin(size - 1, 2).name());
            assertEquals(layout, restored);
        }
    }

    @Test
    void resizeKeepsTopLeftAndMovesBorderPins() {
        ChipLayout layout = ChipLayout.empty(32);
        layout.setMetal(0, 4, 4, true);
        layout.setPin(new Pin(31, 10, 1, "Y", PinType.OUTPUT));
        layout.setPin(new Pin(8, 31, 2, "B", PinType.INPUT));
        layout.setPin(new Pin(0, 6, 3, "A", PinType.INPUT));

        ChipLayout grown = layout.resized(64, false);
        assertEquals(64, grown.size());
        assertTrue(grown.metal(0, 4, 4));
        assertNotNull(grown.pin(63, 10));
        assertNotNull(grown.pin(8, 63));
        assertNotNull(grown.pin(0, 6));

        ChipLayout shrunk = grown.resized(32, false);
        assertEquals(32, shrunk.size());
        assertTrue(shrunk.metal(0, 4, 4));
        assertNotNull(shrunk.pin(31, 10));
        assertNotNull(shrunk.pin(8, 31));
        assertNotNull(shrunk.pin(0, 6));
    }

    @Test
    void shrinkThatCutsContentIsRefusedUntilDiscard() {
        ChipLayout layout = ChipLayout.empty(32);
        layout.setMetal(0, 20, 4, true);
        layout.setPin(new Pin(31, 4, 1, "Y", PinType.OUTPUT));
        assertTrue(layout.resizeWouldCut(16));
        assertThrows(IllegalArgumentException.class, () -> layout.resized(16, false));

        ChipLayout cut = layout.resized(16, true);
        assertEquals(16, cut.size());
        assertNotNull(cut.pin(15, 4));
        assertThrows(IndexOutOfBoundsException.class, () -> cut.metal(0, 20, 4));
    }

    @Test
    void toolsPinsClipboardAndAnalysisWorkOnAnEightAndAOneTwentyEight() {
        for (int size : new int[] {8, 128}) {
            ChipLayout layout = ChipLayout.empty(size);
            layout = ChipEditor.placeMosfet(layout, 3, 3, MosfetType.NMOS, Rotation.HORIZONTAL).layout();
            layout = ChipEditor.placePin(layout, 0, 3, "A", PinType.INPUT).layout();
            layout = ChipEditor.placePin(layout, size - 1, 3, "Y", PinType.OUTPUT).layout();
            layout = ChipEditor.placeConductor(layout, 1, 1).layout();
            assertTrue(layout.gate(3, 3));
            assertEquals("Y", layout.pin(size - 1, 3).name());

            ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
            assertEquals(1, netlist.nmosCount());
            assertEquals(2, netlist.pinCount());

            ChipClipboard clip = ChipClipboard.copy(layout, 1, 1, 2, 2);
            EditResult pasted = clip.paste(ChipLayout.empty(size), 4, 4);
            assertTrue(pasted.applied());
            assertTrue(pasted.layout().metal(0, 4, 4));

            ChipClipboard tooBig = ChipClipboard.copy(ChipLayout.empty(128), 0, 0, 20, 20);
            if (size < 21) {
                assertFalse(tooBig.paste(ChipLayout.empty(size), 0, 0).applied());
            }

            ChipLogicSimulator simulator = new ChipLogicSimulator();
            simulator.load(layout);
            simulator.settle();
        }
    }

    @Test
    void denseHundredTwentyEightByEightStaysInsideStorageCaps() {
        ChipLayout layout = dense(128, 8);
        byte[] bytes = layout.toBytes();
        assertEquals(layout, ChipLayout.fromBytes(bytes));
        assertTrue(bytes.length < BlueprintLimits.MAX_BYTES, "layout bytes " + bytes.length);
        String encoded = layout.toBase64();
        assertTrue(encoded.length() > 0);

        long started = System.nanoTime();
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        long millis = (System.nanoTime() - started) / 1_000_000L;
        assertTrue(netlist.netCount() > 0);
        assertTrue(millis < 5_000, "netlist took " + millis + " ms");
    }

    private static ChipLayout dense(int size, int layers) {
        ChipLayout layout = ChipLayout.empty(size);
        layout.setMetalLayers(layers);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                for (int layer = 0; layer < layers; layer++) {
                    layout.setMetal(layer, x, y, true);
                }
            }
        }
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                for (int layer = 0; layer < layers; layer++) {
                    if (x + 1 < size) {
                        layout.linkMetal(layer, x, y, x + 1, y);
                    }
                }
            }
        }
        return layout;
    }

    private static byte[] legacyV5() throws Exception {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(raw);
        out.writeInt(ChipLayout.MAGIC_V5);
        out.writeByte(32);
        out.writeByte(1);
        for (int i = 0; i < ChipLayout.CELLS; i++) {
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            out.writeByte(0);
            int x = i % 32;
            int y = i / 32;
            out.writeByte(y == 8 && x == 3 ? 1 : 0);
            out.writeByte(0);
        }
        out.writeShort(0);
        out.writeShort(0);
        out.writeShort(0);
        out.writeShort(0);
        out.writeShort(0);
        out.writeByte(0);
        out.flush();
        return raw.toByteArray();
    }
}
