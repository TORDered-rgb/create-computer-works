package com.computerworks.client;

import java.nio.file.Path;

import com.computerworks.blueprint.LidImages;
import com.computerworks.blueprint.LidMarkings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Markings in a unit square, used by the held-item renderer. */
final class LidItemMarks {
    private LidItemMarks() {
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, int light, LidMarkings markings, Path configDir) {
        Font font = Minecraft.getInstance().font;
        for (LidMarkings.Element element : markings.elements()) {
            if (element instanceof LidMarkings.Text text && !text.text().isEmpty()) {
                pose.pushPose();
                pose.translate(text.x() / 1000f, 1f - text.y() / 1000f, 0.01f);
                pose.mulPose(Axis.ZP.rotationDegrees(180f));
                float scale = 0.04f * text.size();
                pose.scale(scale, scale, scale);
                var label = Component.literal(text.text()).withStyle(Style.EMPTY
                        .withBold(text.bold()).withItalic(text.italic())
                        .withUnderlined(text.underline()).withStrikethrough(text.strikethrough()));
                font.drawInBatch(label, 0, 0, text.color(), false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
                pose.popPose();
            } else if (element instanceof LidMarkings.Image image) {
                drawImage(pose, buffers, image, configDir);
            }
        }
    }

    private static void drawImage(PoseStack pose, MultiBufferSource buffers, LidMarkings.Image image, Path configDir) {
        LidImages.Sprite sprite = LidImages.resolve(image, configDir);
        if (sprite == null) {
            return;
        }
        float x0 = image.x() / 1000f;
        float y1 = 1f - image.y() / 1000f;
        float x1 = (image.x() + image.width()) / 1000f;
        float y0 = 1f - (image.y() + image.height()) / 1000f;
        VertexConsumer consumer = buffers.getBuffer(RenderType.debugQuads());
        var matrix = pose.last().pose();
        int[] pixels = sprite.argb();
        float cw = (x1 - x0) / sprite.width();
        float ch = (y1 - y0) / sprite.height();
        for (int py = 0; py < sprite.height(); py++) {
            for (int px = 0; px < sprite.width(); px++) {
                int color = LidImages.tintPixel(pixels[px + py * sprite.width()], image.tint(), sprite.grayscale());
                int alpha = (color >>> 24) & 0xFF;
                if (alpha == 0) {
                    continue;
                }
                float xa = x0 + px * cw;
                float xb = xa + cw;
                float ya = y1 - (py + 1) * ch;
                float yb = ya + ch;
                int r = (color >> 16) & 0xFF;
                int g = (color >> 8) & 0xFF;
                int b = color & 0xFF;
                consumer.addVertex(matrix, xa, ya, 0.01f).setColor(r, g, b, alpha);
                consumer.addVertex(matrix, xa, yb, 0.01f).setColor(r, g, b, alpha);
                consumer.addVertex(matrix, xb, yb, 0.01f).setColor(r, g, b, alpha);
                consumer.addVertex(matrix, xb, ya, 0.01f).setColor(r, g, b, alpha);
            }
        }
    }
}
