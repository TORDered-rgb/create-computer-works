package com.computerworks.blueprint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class LidMarkingsTest {
    @Test
    void oldCompiledChipLoadsWithAPlainLid() {
        ChipCompiler.Result compiled = ChipCompiler.compile("inv", inverter());
        assertTrue(compiled.ok(), compiled.errorKey());
        byte[] unmarked = CompiledChipCodec.write(compiled.chip());
        CompiledChip old = CompiledChipCodec.read(unmarked);
        assertTrue(old.markings().isEmpty());
        assertEquals(compiled.chip().packagePins(), old.packagePins());
        assertArrayEquals(unmarked, CompiledChipCodec.write(old));
    }

    @Test
    void markingsRoundTripOnTheChipAndTheBlueprint() {
        LidMarkings markings = LidMarkings.of(java.util.List.of(
                new LidMarkings.Text(120, 200, "SR", 0xFFFFE08A, 2, true, true, true, false),
                new LidMarkings.Image(400, 300, 180, 180, "fan", 0xFF9AD7FF, new byte[0])
        ));
        ChipLayout layout = inverter();
        layout.setMarkings(markings);
        ChipLayout restoredLayout = ChipLayout.fromBytes(layout.toBytes());
        assertEquals(markings, restoredLayout.markings());

        ChipCompiler.Result compiled = ChipCompiler.compile("marked", restoredLayout);
        assertTrue(compiled.ok(), compiled.errorKey());
        CompiledChip restored = CompiledChipCodec.read(CompiledChipCodec.write(compiled.chip()));
        assertEquals(markings, restored.markings());
        assertFalse(restored.markings().isEmpty());
    }

    @Test
    void stockImagesAreTheShippedGrayAlphaFiles() throws Exception {
        byte[] fan = resource("/assets/computerworks/textures/marking/fan.png");
        byte[] antenna = resource("/assets/computerworks/textures/marking/antenna.png");
        LidImages.Sprite fanSprite = LidImages.decode("fan", "fan", fan, false);
        LidImages.Sprite antennaSprite = LidImages.decode("antenna", "antenna", antenna, false);
        assertEquals(16, fanSprite.width());
        assertEquals(16, fanSprite.height());
        assertTrue(fanSprite.grayscale());
        assertTrue(antennaSprite.grayscale());
        int tinted = LidImages.tintPixel(0xFF808080, 0xFFFF0000, true);
        assertEquals(0xFF800000, tinted);
    }

    @Test
    void playerFolderIsCreatedAndOversizedImagesAreRejected() throws Exception {
        Path config = Files.createTempDirectory("cw-config");
        LidImages.ensureFolder(config);
        assertTrue(Files.isDirectory(config.resolve("computerworks").resolve("images")));
        int[] big = new int[65 * 65];
        byte[] png = LidImages.encodePng(65, 65, big);
        assertEquals(null, LidImages.decode("big", "big", png, true));
    }

    private static ChipLayout inverter() {
        ChipLayout layout = ChipLayout.empty();
        layout = BlueprintTestKit.stamp(layout, 16, 1, MosfetType.PMOS, Rotation.HORIZONTAL);
        layout = BlueprintTestKit.stamp(layout, 16, 4, MosfetType.NMOS, Rotation.HORIZONTAL);
        layout = ChipEditor.placePin(layout, 16, 0, "IN", PinType.INPUT).layout();
        layout = BlueprintTestKit.wire(layout, 15, 0, 15, 1);
        layout.setContactDiff(15, 1, true);
        layout = ChipEditor.placePin(layout, 15, 0, "VDD", PinType.CONSTANT_1).layout();
        layout = BlueprintTestKit.wire(layout, 0, 4, 15, 4);
        layout.setContactDiff(15, 4, true);
        layout = ChipEditor.placePin(layout, 0, 4, "GND", PinType.CONSTANT_0).layout();
        layout.setContactDiff(17, 1, true);
        layout.setContactDiff(17, 4, true);
        layout = BlueprintTestKit.wire(layout, 17, 1, 17, 4);
        layout = BlueprintTestKit.wire(layout, 17, 2, 31, 2);
        layout = ChipEditor.placePin(layout, 31, 2, "OUT", PinType.OUTPUT).layout();
        return layout;
    }

    private static byte[] resource(String path) throws Exception {
        try (var in = LidMarkingsTest.class.getResourceAsStream(path)) {
            assertTrue(in != null, path);
            return in.readAllBytes();
        }
    }
}
