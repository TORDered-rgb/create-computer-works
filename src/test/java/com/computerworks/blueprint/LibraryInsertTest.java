package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LibraryInsertTest {
    @Test
    void edgePinsStayPinsAndInteriorPinsBecomeMarkers() {
        ChipLayout source = ChipLayout.empty();
        source.setPin(new Pin(0, 4, 1, "IN", PinType.INPUT));
        source.setMetal(0, 4, true);
        ChipClipboard clip = ChipClipboard.copy(source, 0, 3, 2, 5);

        EditResult edge = clip.pasteLibrary(ChipLayout.empty(), 0, 3);
        assertTrue(edge.applied());
        assertNotNull(edge.layout().pin(0, 4));
        assertEquals("IN", edge.layout().pin(0, 4).name());
        assertNull(edge.layout().marker(0, 4));

        EditResult interior = clip.pasteLibrary(ChipLayout.empty(), 8, 8);
        assertTrue(interior.applied());
        assertNull(interior.layout().pin(8, 9));
        assertNotNull(interior.layout().marker(8, 9));
        assertEquals("IN", interior.layout().marker(8, 9).name());
        assertEquals(0, interior.layout().pins().size());
        assertEquals(0, ChipNetlistAnalyzer.analyze(interior.layout()).pinCount());
    }

    @Test
    void markersRoundTripAndStayOffTheNetlist() {
        ChipLayout layout = ChipLayout.empty();
        layout.setMarker(new PinMarker(10, 10, "OUT"));
        ChipLayout restored = ChipLayout.fromBytes(layout.toBytes());
        assertEquals(layout, restored);
        assertEquals("OUT", restored.marker(10, 10).name());
        assertTrue(restored.pins().isEmpty());
        assertEquals(0, ChipNetlistAnalyzer.analyze(restored).pinCount());
        assertEquals(ChipLayout.empty(), ChipLayout.fromBytes(ChipLayout.empty().toBytes()));
    }

    @Test
    void textToolPlacesTheSameMarkerLibraryInsertUses() {
        EditResult placed = ChipEditor.placeMarker(ChipLayout.empty(), 6, 7, "Q0");
        assertTrue(placed.applied());
        assertEquals("Q0", placed.layout().marker(6, 7).name());
        assertNull(placed.layout().pin(6, 7));
        ChipLayout restored = ChipLayout.fromBytes(placed.layout().toBytes());
        assertEquals("Q0", restored.marker(6, 7).name());
        assertEquals(0, ChipNetlistAnalyzer.analyze(restored).pinCount());
    }
}
