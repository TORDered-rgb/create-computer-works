package com.computerworks.client;

import com.computerworks.blueprint.LidImages;
import com.computerworks.blueprint.LidMarkings;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Draws lid markings clipped to a rectangle. The pin-1 notch is redrawn by the caller. */
public final class LidPainter {
    private LidPainter() {
    }

    public static void draw(
            GuiGraphics graphics,
            Font font,
            LidMarkings markings,
            int left,
            int top,
            int right,
            int bottom,
            java.nio.file.Path configDir
    ) {
        if (markings == null || markings.isEmpty() || right <= left || bottom <= top) {
            return;
        }
        graphics.enableScissor(left, top, right, bottom);
        int width = right - left;
        int height = bottom - top;
        for (LidMarkings.Element element : markings.elements()) {
            if (element instanceof LidMarkings.Image image) {
                drawImage(graphics, image, left, top, width, height, configDir);
            } else if (element instanceof LidMarkings.Text text) {
                drawText(graphics, font, text, left, top, width, height);
            }
        }
        graphics.disableScissor();
    }

    public static int toScreen(int unit, int origin, int span) {
        return origin + Math.round(unit * span / (float) LidMarkings.SPACE);
    }

    public static int toUnit(int screen, int origin, int span) {
        if (span <= 0) {
            return 0;
        }
        return LidMarkings.clamp(Math.round((screen - origin) * LidMarkings.SPACE / (float) span));
    }

    private static void drawText(GuiGraphics graphics, Font font, LidMarkings.Text text, int left, int top, int width, int height) {
        if (text.text().isEmpty()) {
            return;
        }
        MutableComponent label = Component.literal(text.text()).withStyle(Style.EMPTY
                .withBold(text.bold())
                .withItalic(text.italic())
                .withUnderlined(text.underline())
                .withStrikethrough(text.strikethrough()));
        int x = toScreen(text.x(), left, width);
        int y = toScreen(text.y(), top, height);
        float scale = text.size();
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1f);
        graphics.drawString(font, label, 0, 0, text.color(), false);
        graphics.pose().popPose();
    }

    private static void drawImage(
            GuiGraphics graphics,
            LidMarkings.Image image,
            int left,
            int top,
            int width,
            int height,
            java.nio.file.Path configDir
    ) {
        LidImages.Sprite sprite = LidImages.resolve(image, configDir);
        if (sprite == null) {
            return;
        }
        int x0 = toScreen(image.x(), left, width);
        int y0 = toScreen(image.y(), top, height);
        int x1 = toScreen(image.x() + image.width(), left, width);
        int y1 = toScreen(image.y() + image.height(), top, height);
        int dw = Math.max(1, x1 - x0);
        int dh = Math.max(1, y1 - y0);
        int[] pixels = sprite.argb();
        for (int py = 0; py < dh; py++) {
            int sy = Math.min(sprite.height() - 1, py * sprite.height() / dh);
            for (int px = 0; px < dw; px++) {
                int sx = Math.min(sprite.width() - 1, px * sprite.width() / dw);
                int color = LidImages.tintPixel(pixels[sx + sy * sprite.width()], image.tint(), sprite.grayscale());
                if ((color >>> 24) == 0) {
                    continue;
                }
                graphics.fill(x0 + px, y0 + py, x0 + px + 1, y0 + py + 1, color);
            }
        }
    }
}
