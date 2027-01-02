package com.computerworks.client;

import java.util.LinkedHashMap;
import java.util.Map;

import org.joml.Matrix4f;

import com.computerworks.ComputerWorks;
import com.computerworks.blueprint.LidImages;
import com.computerworks.blueprint.LidMarkings;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Rasterizes one chip's lid markings into a texture the size of the default editor preview.
 * Text uses the same font-pixel scale as the Lid tab, then the texture is mapped onto the lid.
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
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "lid/" + Integer.toHexString(key.hashCode()));
        TextureTarget target = rasterize(markings, width, height);
        Minecraft.getInstance().getTextureManager().register(id, new TargetTexture(target));
        CACHE.put(key, id);
        return id;
    }

    private static TextureTarget rasterize(LidMarkings markings, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        TextureTarget target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
        target.setClearColor(0f, 0f, 0f, 0f);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, width, height, 0, -1000, 1000), VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.viewport(0, 0, width, height);
        RenderSystem.enableScissor(0, 0, width, height);
        PoseStack pose = new PoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Font font = minecraft.font;
        for (LidMarkings.Element element : markings.elements()) {
            if (element instanceof LidMarkings.Image image) {
                drawImage(pose, buffers, image, width, height);
            } else if (element instanceof LidMarkings.Text text) {
                drawText(pose, buffers, font, text, width, height);
            }
        }
        buffers.endBatch();
        RenderSystem.disableScissor();
        RenderSystem.restoreProjectionMatrix();
        target.unbindWrite();
        minecraft.getMainRenderTarget().bindWrite(true);
        return target;
    }

    private static void drawText(PoseStack pose, MultiBufferSource.BufferSource buffers, Font font, LidMarkings.Text text, int width, int height) {
        if (text.text().isEmpty()) {
            return;
        }
        float x = text.x() * width / (float) LidMarkings.SPACE;
        float y = text.y() * height / (float) LidMarkings.SPACE;
        var label = Component.literal(text.text()).withStyle(Style.EMPTY
                .withBold(text.bold())
                .withItalic(text.italic())
                .withUnderlined(text.underline())
                .withStrikethrough(text.strikethrough()));
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(text.size(), text.size(), 1f);
        font.drawInBatch(label, 0, 0, text.color(), false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, 0xF000F0);
        pose.popPose();
    }

    private static void drawImage(PoseStack pose, MultiBufferSource.BufferSource buffers, LidMarkings.Image image, int width, int height) {
        LidImages.Sprite sprite = LidImages.resolve(image, FMLPaths.CONFIGDIR.get());
        if (sprite == null) {
            return;
        }
        float x0 = image.x() * width / (float) LidMarkings.SPACE;
        float y0 = image.y() * height / (float) LidMarkings.SPACE;
        float x1 = (image.x() + image.width()) * width / (float) LidMarkings.SPACE;
        float y1 = (image.y() + image.height()) * height / (float) LidMarkings.SPACE;
        int dw = Math.max(1, Math.round(x1 - x0));
        int dh = Math.max(1, Math.round(y1 - y0));
        VertexConsumer consumer = buffers.getBuffer(RenderType.gui());
        var matrix = pose.last().pose();
        int[] pixels = sprite.argb();
        for (int py = 0; py < dh; py++) {
            int sy = Math.min(sprite.height() - 1, py * sprite.height() / dh);
            for (int px = 0; px < dw; px++) {
                int sx = Math.min(sprite.width() - 1, px * sprite.width() / dw);
                int color = LidImages.tintPixel(pixels[sx + sy * sprite.width()], image.tint(), sprite.grayscale());
                int alpha = (color >>> 24) & 0xFF;
                if (alpha == 0) {
                    continue;
                }
                float xa = x0 + px;
                float ya = y0 + py;
                consumer.addVertex(matrix, xa, ya + 1, 0).setColor(color);
                consumer.addVertex(matrix, xa + 1, ya + 1, 0).setColor(color);
                consumer.addVertex(matrix, xa + 1, ya, 0).setColor(color);
                consumer.addVertex(matrix, xa, ya, 0).setColor(color);
            }
        }
    }

    private static final class TargetTexture extends AbstractTexture {
        private final TextureTarget target;

        private TargetTexture(TextureTarget target) {
            this.target = target;
        }

        @Override
        public int getId() {
            return target.getColorTextureId();
        }

        @Override
        public void load(ResourceManager manager) {
        }

        @Override
        public void close() {
            target.destroyBuffers();
            super.close();
        }
    }
}
