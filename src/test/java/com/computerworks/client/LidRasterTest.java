package com.computerworks.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.Test;

import com.computerworks.blueprint.LidMarkings;

class LidRasterTest {
    @Test
    void dLatchAndFanStayInsideTheLid() throws Exception {
        byte[] font = asciiFont();
        LidRaster raster = new LidRaster(font);
        int[] size = LidAtlas.rasterSize(6);
        int width = size[2] - size[0];
        int height = size[3] - size[1];
        LidMarkings markings = LidMarkings.of(java.util.List.of(
                new LidMarkings.Text(80, 120, "D Latch", 0xFFF4F0E4, 2, false, true, false, false),
                new LidMarkings.Image(620, 80, 220, 220, "fan", 0xFFFFFFFF, new byte[0])
        ));
        int[] pixels = raster.raster(markings, width, height, Files.createTempDirectory("lid"));
        int inside = 0;
        int outside = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (((pixels[x + y * width] >>> 24) & 0xFF) == 0) {
                    continue;
                }
                if (x >= 0 && y >= 0 && x < width && y < height) {
                    inside++;
                } else {
                    outside++;
                }
            }
        }
        assertTrue(inside > 20, "expected lid pixels, got " + inside);
        assertTrue(outside == 0, "pixels outside the lid");
        // A mark placed past the right edge must be clipped away.
        LidMarkings overflow = LidMarkings.of(java.util.List.of(
                new LidMarkings.Text(980, 100, "D Latch", 0xFFFFFFFF, 2, false, false, false, false)
        ));
        int[] clipped = raster.raster(overflow, width, height, null);
        int drawn = 0;
        for (int pixel : clipped) {
            if (((pixel >>> 24) & 0xFF) != 0) {
                drawn++;
            }
        }
        assertTrue(drawn < inside, "overflow text should be clipped");
    }

    private static byte[] asciiFont() throws Exception {
        java.nio.file.Path[] candidates = {
                java.nio.file.Path.of("build/moddev/artifacts/neoforge-21.1.269-client-extra-aka-minecraft-resources.jar"),
                java.nio.file.Path.of("/workspace/build/moddev/artifacts/neoforge-21.1.269-client-extra-aka-minecraft-resources.jar")
        };
        for (java.nio.file.Path candidate : candidates) {
            if (!Files.isRegularFile(candidate)) {
                continue;
            }
            try (ZipFile zip = new ZipFile(candidate.toFile())) {
                return zip.getInputStream(zip.getEntry("assets/minecraft/textures/font/ascii.png")).readAllBytes();
            }
        }
        throw new AssertionError("ascii.png was not found");
    }
}
