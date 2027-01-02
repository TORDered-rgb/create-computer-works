package com.computerworks.blueprint;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Text and images printed on a DIP lid. Coordinates are thousandths of the lid,
 * so the same markings fit every package size. An empty list is a plain lid.
 */
public final class LidMarkings {
    public static final int SPACE = 1000;
    public static final int MAX_ELEMENTS = 24;
    public static final int MAX_TEXT = 32;
    public static final int MAX_IMAGE = 64;
    public static final int MAX_IMAGE_BYTES = 24_000;
    private static final int MAGIC = 0x43574C44;

    private final List<Element> elements;

    private LidMarkings(List<Element> elements) {
        this.elements = List.copyOf(elements);
    }

    public static LidMarkings empty() {
        return new LidMarkings(List.of());
    }

    public static LidMarkings of(List<Element> elements) {
        if (elements == null || elements.isEmpty()) {
            return empty();
        }
        if (elements.size() > MAX_ELEMENTS) {
            throw new IllegalArgumentException("too many lid markings");
        }
        List<Element> copy = new ArrayList<>(elements.size());
        for (Element element : elements) {
            copy.add(Objects.requireNonNull(element, "marking").sanitized());
        }
        return new LidMarkings(copy);
    }

    public List<Element> elements() {
        return elements;
    }

    public boolean isEmpty() {
        return elements.isEmpty();
    }

    public LidMarkings with(Element element) {
        List<Element> next = new ArrayList<>(elements);
        if (next.size() >= MAX_ELEMENTS) {
            return this;
        }
        next.add(element.sanitized());
        return of(next);
    }

    public LidMarkings replace(int index, Element element) {
        if (index < 0 || index >= elements.size()) {
            return this;
        }
        List<Element> next = new ArrayList<>(elements);
        next.set(index, element.sanitized());
        return of(next);
    }

    public LidMarkings remove(int index) {
        if (index < 0 || index >= elements.size()) {
            return this;
        }
        List<Element> next = new ArrayList<>(elements);
        next.remove(index);
        return of(next);
    }

    public byte[] toBytes() {
        if (elements.isEmpty()) {
            return new byte[0];
        }
        try {
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(raw);
            out.writeInt(MAGIC);
            out.writeByte(elements.size());
            for (Element element : elements) {
                element.write(out);
            }
            out.flush();
            return raw.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static LidMarkings fromBytes(byte[] data) {
        if (data == null || data.length == 0) {
            return empty();
        }
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            if (in.readInt() != MAGIC) {
                throw new IllegalArgumentException("bad lid markings");
            }
            int count = in.readUnsignedByte();
            if (count > MAX_ELEMENTS) {
                throw new IllegalArgumentException("too many lid markings");
            }
            List<Element> elements = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                elements.add(Element.read(in));
            }
            if (in.read() != -1) {
                throw new IllegalArgumentException("trailing lid markings");
            }
            return of(elements);
        } catch (IOException exception) {
            throw new IllegalArgumentException("truncated lid markings", exception);
        }
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof LidMarkings other && elements.equals(other.elements);
    }

    @Override
    public int hashCode() {
        return elements.hashCode();
    }

    public sealed interface Element permits Text, Image {
        int x();

        int y();

        Element moved(int x, int y);

        Element sanitized();

        void write(DataOutputStream out) throws IOException;

        static Element read(DataInputStream in) throws IOException {
            int kind = in.readUnsignedByte();
            if (kind == 1) {
                return Text.read(in);
            }
            if (kind == 2) {
                return Image.read(in);
            }
            throw new IllegalArgumentException("bad lid marking");
        }
    }

    public record Text(
            int x,
            int y,
            String text,
            int color,
            int size,
            boolean bold,
            boolean italic,
            boolean underline,
            boolean strikethrough
    ) implements Element {
        @Override
        public Element moved(int x, int y) {
            return new Text(x, y, text, color, size, bold, italic, underline, strikethrough);
        }

        @Override
        public Text sanitized() {
            String clean = BlueprintText.sanitize(text, MAX_TEXT);
            int scale = Math.max(1, Math.min(4, size));
            return new Text(clamp(x), clamp(y), clean, color | 0xFF000000, scale, bold, italic, underline, strikethrough);
        }

        @Override
        public void write(DataOutputStream out) throws IOException {
            out.writeByte(1);
            out.writeShort(x);
            out.writeShort(y);
            out.writeUTF(text);
            out.writeInt(color);
            out.writeByte(size);
            int flags = (bold ? 1 : 0) | (italic ? 2 : 0) | (underline ? 4 : 0) | (strikethrough ? 8 : 0);
            out.writeByte(flags);
        }

        static Text read(DataInputStream in) throws IOException {
            int x = in.readUnsignedShort();
            int y = in.readUnsignedShort();
            String text = in.readUTF();
            int color = in.readInt();
            int size = in.readUnsignedByte();
            int flags = in.readUnsignedByte();
            return new Text(x, y, text, color, size, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0);
        }
    }

    public record Image(
            int x,
            int y,
            int width,
            int height,
            String imageId,
            int tint,
            byte[] png
    ) implements Element {
        public Image {
            png = png == null ? new byte[0] : png.clone();
            imageId = imageId == null ? "" : imageId;
        }

        @Override
        public byte[] png() {
            return png.clone();
        }

        @Override
        public Element moved(int x, int y) {
            return new Image(x, y, width, height, imageId, tint, png);
        }

        public Image resized(int width, int height) {
            return new Image(x, y, width, height, imageId, tint, png);
        }

        @Override
        public Image sanitized() {
            int w = Math.max(20, Math.min(SPACE, width));
            int h = Math.max(20, Math.min(SPACE, height));
            byte[] pixels = png.length > MAX_IMAGE_BYTES ? new byte[0] : png;
            String id = imageId.length() > 64 ? imageId.substring(0, 64) : imageId;
            return new Image(clamp(x), clamp(y), w, h, id, tint | 0xFF000000, pixels);
        }

        @Override
        public void write(DataOutputStream out) throws IOException {
            out.writeByte(2);
            out.writeShort(x);
            out.writeShort(y);
            out.writeShort(width);
            out.writeShort(height);
            out.writeUTF(imageId);
            out.writeInt(tint);
            out.writeInt(png.length);
            out.write(png);
        }

        static Image read(DataInputStream in) throws IOException {
            int x = in.readUnsignedShort();
            int y = in.readUnsignedShort();
            int width = in.readUnsignedShort();
            int height = in.readUnsignedShort();
            String id = in.readUTF();
            int tint = in.readInt();
            int length = in.readInt();
            if (length < 0 || length > MAX_IMAGE_BYTES) {
                throw new IllegalArgumentException("lid image is too large");
            }
            byte[] png = in.readNBytes(length);
            if (png.length != length) {
                throw new IllegalArgumentException("truncated lid image");
            }
            return new Image(x, y, width, height, id, tint, png);
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof Image other
                    && x == other.x && y == other.y && width == other.width && height == other.height
                    && tint == other.tint && imageId.equals(other.imageId) && Arrays.equals(png, other.png);
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, y, width, height, imageId, tint, Arrays.hashCode(png));
        }
    }

    public static int clamp(int value) {
        return Math.max(0, Math.min(SPACE, value));
    }
}
