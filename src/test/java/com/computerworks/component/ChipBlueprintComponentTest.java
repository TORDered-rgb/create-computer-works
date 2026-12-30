package com.computerworks.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.computerworks.blueprint.ChipEditor;
import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.MosfetType;
import com.computerworks.blueprint.Rotation;
import com.mojang.serialization.JsonOps;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

class ChipBlueprintComponentTest {
    @Test
    void codecRoundTripKeepsTheStampedPmos() {
        ChipLayout layout = ChipEditor.placeMosfet(ChipLayout.empty(), 8, 8, MosfetType.PMOS, Rotation.HORIZONTAL).layout();
        ChipBlueprintComponent original = new ChipBlueprintComponent("Инвертор", layout);

        var encoded = ChipBlueprintComponent.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        ChipBlueprintComponent decoded = ChipBlueprintComponent.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();

        assertEquals(original, decoded);
        assertTrue(decoded.layout().gate(8, 8));
        assertEquals(layout.toBase64(), decoded.layout().toBase64());
        assertTrue(encoded.toString().contains("layout_bytes"));
    }

    @Test
    void legacyBase64LayoutStillLoadsAsThirtyTwo() {
        ChipLayout layout = ChipEditor.placeMosfet(ChipLayout.empty(), 8, 8, MosfetType.PMOS, Rotation.HORIZONTAL).layout();
        String json = "{\"name\":\"Старый\",\"layout\":\"" + layout.toBase64() + "\"}";
        ChipBlueprintComponent decoded = ChipBlueprintComponent.CODEC.parse(JsonOps.INSTANCE, new com.google.gson.JsonParser().parse(json)).getOrThrow();
        assertEquals("Старый", decoded.name());
        assertEquals(32, decoded.layout().size());
        assertTrue(decoded.layout().gate(8, 8));
    }

    @Test
    void streamCodecRoundTripKeepsNameAndLayoutBytes() {
        ChipLayout layout = ChipEditor.placeMosfet(ChipLayout.empty(), 12, 6, MosfetType.NMOS, Rotation.VERTICAL).layout();
        ChipBlueprintComponent original = new ChipBlueprintComponent("PMOS", layout);

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        ChipBlueprintComponent.STREAM_CODEC.encode(buf, original);
        ChipBlueprintComponent decoded = ChipBlueprintComponent.STREAM_CODEC.decode(buf);

        assertEquals(original.name(), decoded.name());
        assertEquals(original, decoded);
        assertTrue(decoded.layout().gate(12, 6));
        assertEquals(0, buf.readableBytes());
    }
}
