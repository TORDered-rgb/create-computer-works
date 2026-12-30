package com.computerworks.powergrid;

import java.util.Base64;

import org.patryk3211.powergrid.circuits.components.properties.ComponentProperty;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Hidden placed-component program. Power Grid's string property truncates at 32 characters,
 * and an NBT string cannot exceed 65535 bytes, so the program is stored as a byte array.
 * Older boards stored the same program as a base64 string.
 */
public final class ProgramProperty extends ComponentProperty<String> {
    public ProgramProperty() {
        super("computerworks", "dip_program");
        hidden();
    }

    @Override
    public String parse(String value) {
        return value == null ? "" : value;
    }

    @Override
    public String toString(String value) {
        return value == null ? "" : value;
    }

    @Override
    public String read(HolderLookup.Provider provider, Tag tag) {
        if (tag instanceof ByteArrayTag bytes) {
            return Base64.getEncoder().encodeToString(bytes.getAsByteArray());
        }
        return tag == null ? "" : tag.getAsString();
    }

    @Override
    public Tag write(HolderLookup.Provider provider, String value) {
        if (value == null || value.isEmpty()) {
            return new ByteArrayTag(new byte[0]);
        }
        try {
            return new ByteArrayTag(Base64.getDecoder().decode(value));
        } catch (IllegalArgumentException exception) {
            return StringTag.valueOf(value);
        }
    }

    @Override
    public String defaultValue() {
        return "";
    }
}
