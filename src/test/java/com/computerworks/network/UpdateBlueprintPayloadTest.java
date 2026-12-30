package com.computerworks.network;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.computerworks.blueprint.ChipEditor;
import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.MosfetType;
import com.computerworks.blueprint.Rotation;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

class UpdateBlueprintPayloadTest {
    @Test
    void payloadRoundTripKeepsPositionNameAndStampedLayout() {
        ChipLayout layout = ChipEditor.placeMosfet(ChipLayout.empty(), 8, 8, MosfetType.PMOS, Rotation.HORIZONTAL).layout();
        UpdateBlueprintPayload original = new UpdateBlueprintPayload(new BlockPos(4, 70, -2), "Чертёж", layout.toBytes());

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        UpdateBlueprintPayload.STREAM_CODEC.encode(buf, original);
        UpdateBlueprintPayload decoded = UpdateBlueprintPayload.STREAM_CODEC.decode(buf);

        assertEquals(original.pos(), decoded.pos());
        assertEquals(original.name(), decoded.name());
        assertArrayEquals(original.layout(), decoded.layout());
        ChipLayout restored = ChipLayout.fromBytes(decoded.layout());
        assertEquals(layout, restored);
        assertEquals(0, buf.readableBytes());
    }
}
