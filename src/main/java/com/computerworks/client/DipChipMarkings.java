package com.computerworks.client;

import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.components.Component;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;

import com.computerworks.blueprint.CompiledChip;
import com.computerworks.blueprint.CompiledChipCodec;
import com.computerworks.blueprint.LidImages;
import com.computerworks.blueprint.LidMarkings;
import com.computerworks.powergrid.DipChipComponent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.neoforged.fml.loading.FMLPaths;

/** Lid markings on a DIP chip mounted on a Power Grid circuit board. */
public final class DipChipMarkings {
    private DipChipMarkings() {
    }

    public static void renderBoard(
            CircuitBoardBlockEntity board,
            PoseStack pose,
            MultiBufferSource buffers,
            int light
    ) {
        for (PlacedComponent placed : board.getSchematic().components()) {
            if (placed.destroyed || !(placed.component instanceof DipChipComponent dip)) {
                continue;
            }
            CompiledChip chip = chipOf(placed);
            if (chip == null || chip.markings().isEmpty()) {
                continue;
            }
            pose.pushPose();
            pose.translate(placed.x / 16f, org.patryk3211.powergrid.circuits.components.Component.BASE_Y, placed.y / 16f);
            renderLid(pose, buffers, light, dip, chip.markings());
            pose.popPose();
        }
    }

    public static void renderLid(PoseStack pose, MultiBufferSource buffers, int light, DipChipComponent dip, LidMarkings markings) {
        int pins = dip.pins();
        float left = LidAspect.BODY_MIN / 16f;
        float right = LidAspect.BODY_MAX_X / 16f;
        float top = LidAspect.BODY_MIN / 16f;
        float bottom = LidAspect.bodyMaxZ(pins) / 16f;
        float imageY = 2.12f / 16f;
        float textY = 2.18f / 16f;
        Font font = Minecraft.getInstance().font;
        for (LidMarkings.Element element : markings.elements()) {
            if (element instanceof LidMarkings.Image image) {
                drawImage(pose, buffers, image, left, top, right, bottom, imageY);
            } else if (element instanceof LidMarkings.Text text) {
                drawText(pose, buffers, font, text, left, top, right, bottom, textY);
            }
        }
    }

    private static void drawText(
            PoseStack pose,
            MultiBufferSource buffers,
            Font font,
            LidMarkings.Text text,
            float left,
            float top,
            float right,
            float bottom,
            float y
    ) {
        if (text.text().isEmpty()) {
            return;
        }
        float x = left + (right - left) * text.x() / LidMarkings.SPACE;
        float z = top + (bottom - top) * text.y() / LidMarkings.SPACE;
        if (x < left || x > right || z < top || z > bottom) {
            return;
        }
        MutableComponent label = net.minecraft.network.chat.Component.literal(text.text()).withStyle(Style.EMPTY
                .withBold(text.bold())
                .withItalic(text.italic())
                .withUnderlined(text.underline())
                .withStrikethrough(text.strikethrough()));
        pose.pushPose();
        pose.translate(x, y, z);
        // +90 laid the glyphs face-down, so the lid hid them. -90 faces the text up.
        pose.mulPose(Axis.XP.rotationDegrees(-90f));
        float scale = 0.0078125f * text.size();
        pose.scale(scale, -scale, scale);
        int fullBright = 0xF000F0;
        font.drawInBatch(label, 0, 0, text.color(), false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0, fullBright);
        pose.popPose();
    }

    private static void drawImage(
            PoseStack pose,
            MultiBufferSource buffers,
            LidMarkings.Image image,
            float left,
            float top,
            float right,
            float bottom,
            float y
    ) {
        LidImages.Sprite sprite = LidImages.resolve(image, FMLPaths.CONFIGDIR.get());
        if (sprite == null) {
            return;
        }
        float x0 = left + (right - left) * image.x() / LidMarkings.SPACE;
        float z0 = top + (bottom - top) * image.y() / LidMarkings.SPACE;
        float x1 = left + (right - left) * (image.x() + image.width()) / LidMarkings.SPACE;
        float z1 = top + (bottom - top) * (image.y() + image.height()) / LidMarkings.SPACE;
        x0 = Math.max(left, x0);
        z0 = Math.max(top, z0);
        x1 = Math.min(right, x1);
        z1 = Math.min(bottom, z1);
        if (x1 <= x0 || z1 <= z0) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(RenderType.debugQuads());
        int[] pixels = sprite.argb();
        float cellW = (x1 - x0) / sprite.width();
        float cellH = (z1 - z0) / sprite.height();
        var matrix = pose.last().pose();
        for (int py = 0; py < sprite.height(); py++) {
            for (int px = 0; px < sprite.width(); px++) {
                int color = LidImages.tintPixel(pixels[px + py * sprite.width()], image.tint(), sprite.grayscale());
                int alpha = (color >>> 24) & 0xFF;
                if (alpha == 0) {
                    continue;
                }
                float xa = x0 + px * cellW;
                float xb = xa + cellW;
                float za = z0 + py * cellH;
                float zb = za + cellH;
                int r = (color >> 16) & 0xFF;
                int g = (color >> 8) & 0xFF;
                int b = color & 0xFF;
                consumer.addVertex(matrix, xa, y, za).setColor(r, g, b, alpha);
                consumer.addVertex(matrix, xa, y, zb).setColor(r, g, b, alpha);
                consumer.addVertex(matrix, xb, y, zb).setColor(r, g, b, alpha);
                consumer.addVertex(matrix, xb, y, za).setColor(r, g, b, alpha);
            }
        }
    }

    private static CompiledChip chipOf(PlacedComponent placed) {
        String program = placed.get(DipChipComponent.PROGRAM);
        if (program == null || program.isEmpty()) {
            return null;
        }
        try {
            return CompiledChipCodec.fromBase64(program);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
