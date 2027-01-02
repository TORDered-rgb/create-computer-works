package com.computerworks.blueprint;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;

/**
 * Stock lid art shipped with the mod, plus player PNGs in {@code config/computerworks/images}.
 * Player images are capped at 64×64 and stored inside the chip so other clients can draw them.
 */
public final class LidImages {
    public static final String FAN = "fan";
    public static final String ANTENNA = "antenna";

    private LidImages() {
    }

    public record Sprite(String id, String titleKey, int width, int height, int[] argb, boolean grayscale, byte[] png) {
        public Sprite {
            argb = argb.clone();
            png = png == null ? new byte[0] : png.clone();
        }

        @Override
        public int[] argb() {
            return argb.clone();
        }

        @Override
        public byte[] png() {
            return png.clone();
        }
    }

    public static Path folder(Path configDir) {
        return configDir.resolve("computerworks").resolve("images");
    }

    public static void ensureFolder(Path configDir) {
        try {
            Files.createDirectories(folder(configDir));
        } catch (IOException ignored) {
            // The editor still works with the stock images if the folder cannot be created.
        }
    }

    public static List<Sprite> library(Path configDir) {
        List<Sprite> sprites = new ArrayList<>();
        Sprite fan = stock(FAN);
        Sprite antenna = stock(ANTENNA);
        if (fan != null) {
            sprites.add(fan);
        }
        if (antenna != null) {
            sprites.add(antenna);
        }
        if (configDir == null) {
            return sprites;
        }
        Path dir = folder(configDir);
        if (!Files.isDirectory(dir)) {
            return sprites;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.png")) {
            for (Path file : stream) {
                Sprite sprite = readFile(file);
                if (sprite != null) {
                    sprites.add(sprite);
                }
            }
        } catch (IOException ignored) {
            return sprites;
        }
        return sprites;
    }

    public static Sprite stock(String id) {
        String path = "/assets/computerworks/textures/marking/" + id + ".png";
        try (InputStream in = LidImages.class.getResourceAsStream(path)) {
            if (in == null) {
                return null;
            }
            byte[] png = in.readAllBytes();
            return decode(id, "screen.computerworks.lid.image." + id, png, false);
        } catch (IOException exception) {
            return null;
        }
    }

    public static Sprite decode(String id, String titleKey, byte[] png, boolean player) {
        if (png == null || png.length == 0 || png.length > LidMarkings.MAX_IMAGE_BYTES) {
            return null;
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null) {
                return null;
            }
            int width = image.getWidth();
            int height = image.getHeight();
            if (width < 1 || height < 1 || width > LidMarkings.MAX_IMAGE || height > LidMarkings.MAX_IMAGE) {
                return null;
            }
            int[] argb = new int[width * height];
            boolean grayscale = true;
            boolean any = false;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = image.getRGB(x, y);
                    argb[x + y * width] = pixel;
                    int alpha = (pixel >>> 24) & 0xFF;
                    if (alpha == 0) {
                        continue;
                    }
                    any = true;
                    int r = (pixel >> 16) & 0xFF;
                    int g = (pixel >> 8) & 0xFF;
                    int b = pixel & 0xFF;
                    if (r != g || g != b) {
                        grayscale = false;
                    }
                }
            }
            if (!any) {
                grayscale = true;
            }
            byte[] stored = player ? png.clone() : new byte[0];
            return new Sprite(id, titleKey, width, height, argb, grayscale, stored);
        } catch (IOException exception) {
            return null;
        }
    }

    public static Sprite resolve(LidMarkings.Image image, Path configDir) {
        if (image.png().length > 0) {
            Sprite embedded = decode(image.imageId(), image.imageId(), image.png(), true);
            if (embedded != null) {
                return embedded;
            }
        }
        Sprite stock = stock(image.imageId());
        if (stock != null) {
            return stock;
        }
        if (configDir == null || image.imageId().isBlank()) {
            return null;
        }
        Path file = folder(configDir).resolve(safeName(image.imageId()) + ".png");
        return Files.isRegularFile(file) ? readFile(file) : null;
    }

    /** Embed player-folder images that were stored only by name. Stock ids stay as ids. */
    public static LidMarkings embed(LidMarkings markings, Path configDir) {
        if (markings == null || markings.isEmpty()) {
            return LidMarkings.empty();
        }
        List<LidMarkings.Element> next = new ArrayList<>();
        for (LidMarkings.Element element : markings.elements()) {
            if (element instanceof LidMarkings.Image image && image.png().length == 0 && stock(image.imageId()) == null) {
                Sprite sprite = resolve(image, configDir);
                if (sprite != null && sprite.png().length > 0) {
                    next.add(new LidMarkings.Image(image.x(), image.y(), image.width(), image.height(), image.imageId(), image.tint(), sprite.png()));
                    continue;
                }
            }
            next.add(element);
        }
        return LidMarkings.of(next);
    }

    public static int tintPixel(int argb, int tint, boolean grayscale) {
        int alpha = (argb >>> 24) & 0xFF;
        if (alpha == 0) {
            return 0;
        }
        if (!grayscale) {
            return argb;
        }
        int gray = (argb >> 16) & 0xFF;
        int r = (((tint >> 16) & 0xFF) * gray) / 255;
        int g = (((tint >> 8) & 0xFF) * gray) / 255;
        int b = ((tint & 0xFF) * gray) / 255;
        return (alpha << 24) | (r << 16) | (g << 8) | b;
    }

    private static Sprite readFile(Path file) {
        try {
            byte[] png = Files.readAllBytes(file);
            String name = file.getFileName().toString();
            String id = name.toLowerCase(Locale.ROOT).endsWith(".png") ? name.substring(0, name.length() - 4) : name;
            return decode(id, id, png, true);
        } catch (IOException exception) {
            return null;
        }
    }

    private static String safeName(String id) {
        return id.replace('\\', '_').replace('/', '_').replace("..", "_");
    }

    public static Map<String, Sprite> index(List<Sprite> sprites) {
        Map<String, Sprite> map = new LinkedHashMap<>();
        for (Sprite sprite : sprites) {
            map.put(sprite.id(), sprite);
        }
        return map;
    }

    public static byte[] encodePng(int width, int height, int[] argb) {
        try {
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, width, height, argb, 0, width);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException exception) {
            return new byte[0];
        }
    }
}
