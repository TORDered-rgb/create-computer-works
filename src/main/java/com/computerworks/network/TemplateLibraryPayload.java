package com.computerworks.network;

import java.util.function.Consumer;

import com.computerworks.ComputerWorks;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-to-client snapshot of the viewing player's template library. */
public record TemplateLibraryPayload(byte[] library) implements CustomPacketPayload {
    public static final Type<TemplateLibraryPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "template_library")
    );
    public static final int MAX_BYTES = 1_048_576;
    public static Consumer<byte[]> CLIENT_HANDLER = data -> {
    };

    public static final StreamCodec<RegistryFriendlyByteBuf, TemplateLibraryPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeByteArray(payload.library),
            buf -> new TemplateLibraryPayload(buf.readByteArray(MAX_BYTES))
    );

    public static void handle(TemplateLibraryPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            CLIENT_HANDLER.accept(payload.library());
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
