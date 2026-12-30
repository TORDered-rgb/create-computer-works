package com.computerworks.blueprint;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Objects;

/**
 * Name plus layout. Both the Minecraft data component and the unit tests round-trip through this.
 */
public final class BlueprintFile {
    static final int MAGIC = 0x43574231;

    private final String name;
    private final ChipLayout layout;

    public BlueprintFile(String name, ChipLayout layout) {
        this.name = name == null ? "" : name;
        this.layout = Objects.requireNonNull(layout, "layout").copy();
    }

    public String name() {
        return name;
    }

    public ChipLayout layout() {
        return layout.copy();
    }

    public byte[] toBytes() {
        try {
            ByteArrayOutputStream raw = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(raw);
            out.writeInt(MAGIC);
            out.writeUTF(name);
            byte[] body = layout.toBytes();
            out.writeInt(body.length);
            out.write(body);
            out.flush();
            return raw.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static BlueprintFile fromBytes(byte[] data) {
        Objects.requireNonNull(data, "data");
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            if (in.readInt() != MAGIC) {
                throw new IllegalArgumentException("bad blueprint file magic");
            }
            String name = in.readUTF();
            int length = in.readInt();
            if (length < 0 || length > data.length) {
                throw new IllegalArgumentException("bad layout length");
            }
            byte[] body = in.readNBytes(length);
            if (body.length != length) {
                throw new IllegalArgumentException("truncated layout");
            }
            if (in.read() != -1) {
                throw new IllegalArgumentException("trailing blueprint file bytes");
            }
            return new BlueprintFile(name, ChipLayout.fromBytes(body));
        } catch (IOException exception) {
            throw new IllegalArgumentException("truncated blueprint file", exception);
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof BlueprintFile other)) {
            return false;
        }
        return name.equals(other.name) && layout.equals(other.layout);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, layout);
    }

    @Override
    public String toString() {
        return "BlueprintFile[" + name + ", " + Arrays.hashCode(layout.toBytes()) + "]";
    }
}
