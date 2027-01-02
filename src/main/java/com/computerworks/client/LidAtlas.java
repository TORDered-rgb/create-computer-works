package com.computerworks.client;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;

import com.computerworks.ComputerWorks;
import com.computerworks.blueprint.LidMarkings;
import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Uploads a CPU-rasterized lid texture once per marking design.
 */
final class LidAtlas {
    private static final int CANVAS = 224;
    private static final Map<String, ResourceLocation> CACHE = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ResourceLocation> eldest) {
            if (size() <= 32) {
                return false;
            }
            Minecraft.getInstance().getTextureManager().release(eldest.getValue());
            return true;
        }
    };
    private static LidRaster raster;
    private static boolean warned;

    private LidAtlas() {
    }

    static int[] rasterSize(int pins) {
        return LidAspect.preview(8, 20, CANVAS - 8, CANVAS - 58, pins);
    }

    static ResourceLocation texture(LidMarkings markings, int pins) {
        int[] size = rasterSize(pins);
        int width = Math.max(8, size[2] - size[0]);
        int height = Math.max(8, size[3] - size[1]);
        String key = pins + ":" + markings.hashCode() + ":" + width + "x" + height;
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            LidRaster cpu = raster();
            int[] pixels = cpu.raster(markings, width, height, FMLPaths.CONFIGDIR.get());
            NativeImage image = new NativeImage(width, height, true);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    image.setPixelRGBA(x, y, abgr(pixels[x + y * width]));
                }
            }
            DynamicTexture texture = new DynamicTexture(image);
            texture.upload();
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                    ComputerWorks.MOD_ID,
                    "lid/" + Integer.toHexString(key.hashCode())
            );
            Minecraft.getInstance().getTextureManager().register(id, texture);
            CACHE.put(key, id);
            return id;
        } catch (RuntimeException exception) {
            warn(exception);
            return null;
        }
    }

    private static LidRaster raster() {
        if (raster != null) {
            return raster;
        }
        try {
            ResourceLocation font = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/font/ascii.png");
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(font)) {
                raster = new LidRaster(in.readAllBytes());
                return raster;
            }
        } catch (Exception exception) {
            throw new IllegalStateException("ascii font", exception);
        }
    }

    private static int abgr(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        return (a << 24) | (b << 16) | (g << 8) | r;
    }

    private static void warn(RuntimeException exception) {
        if (warned) {
            return;
        }
        warned = true;
        ComputerWorks.LOGGER.warn("Chip lid texture could not be created: {}", exception.toString());
    }
}
