package com.computerworks.client;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.imageio.ImageIO;

import com.computerworks.blueprint.LidImages;
import com.computerworks.blueprint.LidMarkings;

/**
 * CPU raster of lid markings. No framebuffer is used, so Sodium and Iris cannot drop the draw.
 */
public final class LidRaster {
    private final int[] ascii;
    private final int asciiW;
    private final int asciiH;

    public LidRaster(byte[] asciiPng) {
        BufferedImage image = read(asciiPng);
        this.asciiW = image.getWidth();
        this.asciiH = image.getHeight();
        this.ascii = new int[asciiW * asciiH];
        image.getRGB(0, 0, asciiW, asciiH, ascii, 0, asciiW);
    }

    public int[] raster(LidMarkings markings, int width, int height, java.nio.file.Path configDir) {
        int[] pixels = new int[width * height];
        if (markings == null) {
            return pixels;
        }
        for (LidMarkings.Element element : markings.elements()) {
            if (element instanceof LidMarkings.Image image) {
                blitImage(pixels, width, height, image, configDir);
            } else if (element instanceof LidMarkings.Text text) {
                blitText(pixels, width, height, text);
            }
        }
        return pixels;
    }

    private void blitImage(int[] pixels, int width, int height, LidMarkings.Image image, java.nio.file.Path configDir) {
        LidImages.Sprite sprite = LidImages.resolve(image, configDir);
        if (sprite == null) {
            return;
        }
        int x0 = LidPainter.toScreen(image.x(), 0, width);
        int y0 = LidPainter.toScreen(image.y(), 0, height);
        int x1 = LidPainter.toScreen(image.x() + image.width(), 0, width);
        int y1 = LidPainter.toScreen(image.y() + image.height(), 0, height);
        int dw = Math.max(1, x1 - x0);
        int dh = Math.max(1, y1 - y0);
        int[] src = sprite.argb();
        for (int py = 0; py < dh; py++) {
            int sy = Math.min(sprite.height() - 1, py * sprite.height() / dh);
            for (int px = 0; px < dw; px++) {
                int sx = Math.min(sprite.width() - 1, px * sprite.width() / dw);
                int color = LidImages.tintPixel(src[sx + sy * sprite.width()], image.tint(), sprite.grayscale());
                put(pixels, width, height, x0 + px, y0 + py, color);
            }
        }
    }

    private void blitText(int[] pixels, int width, int height, LidMarkings.Text text) {
        if (text.text().isEmpty()) {
            return;
        }
        int originX = LidPainter.toScreen(text.x(), 0, width);
        int originY = LidPainter.toScreen(text.y(), 0, height);
        int scale = Math.max(1, text.size());
        int cursor = 0;
        int color = text.color() | 0xFF000000;
        for (int i = 0; i < text.text().length(); i++) {
            char ch = text.text().charAt(i);
            int advance = drawGlyph(pixels, width, height, ch, originX + cursor * scale, originY, scale, color, text.bold(), text.italic());
            cursor += advance + (text.bold() ? 1 : 0);
        }
        int textW = cursor * scale;
        if (text.underline()) {
            hline(pixels, width, height, originX, originX + textW, originY + 8 * scale, scale, color);
        }
        if (text.strikethrough()) {
            hline(pixels, width, height, originX, originX + textW, originY + 4 * scale, scale, color);
        }
    }

    private int drawGlyph(int[] pixels, int width, int height, char ch, int originX, int originY, int scale, int color, boolean bold, boolean italic) {
        if (ch < 0 || ch > 255) {
            ch = '?';
        }
        int cell = asciiW / 16;
        int col = ch % 16;
        int row = ch / 16;
        int glyphW = glyphWidth(col, row, cell);
        for (int gy = 0; gy < cell; gy++) {
            int shear = italic ? (cell - 1 - gy) / 2 : 0;
            for (int gx = 0; gx < glyphW; gx++) {
                int sample = ascii[(col * cell + gx) + (row * cell + gy) * asciiW];
                if (((sample >>> 24) & 0xFF) < 16) {
                    continue;
                }
                for (int sy = 0; sy < scale; sy++) {
                    for (int sx = 0; sx < scale; sx++) {
                        int x = originX + (gx + shear) * scale + sx;
                        int y = originY + gy * scale + sy;
                        put(pixels, width, height, x, y, color);
                        if (bold) {
                            put(pixels, width, height, x + scale, y, color);
                        }
                    }
                }
            }
        }
        return Math.max(1, glyphW);
    }

    private int glyphWidth(int col, int row, int cell) {
        int width = 0;
        for (int gx = 0; gx < cell; gx++) {
            for (int gy = 0; gy < cell; gy++) {
                int sample = ascii[(col * cell + gx) + (row * cell + gy) * asciiW];
                if (((sample >>> 24) & 0xFF) >= 16) {
                    width = gx + 1;
                }
            }
        }
        return width == 0 ? 4 : width;
    }

    private static void hline(int[] pixels, int width, int height, int x0, int x1, int y, int thickness, int color) {
        for (int t = 0; t < thickness; t++) {
            for (int x = x0; x < x1; x++) {
                put(pixels, width, height, x, y + t, color);
            }
        }
    }

    private static void put(int[] pixels, int width, int height, int x, int y, int color) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            return;
        }
        if (((color >>> 24) & 0xFF) == 0) {
            return;
        }
        pixels[x + y * width] = color;
    }

    private static BufferedImage read(byte[] png) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null) {
                throw new IllegalArgumentException("font png");
            }
            return image;
        } catch (IOException exception) {
            throw new IllegalArgumentException("font png", exception);
        }
    }
}
