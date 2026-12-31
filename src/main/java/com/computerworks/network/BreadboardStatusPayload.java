package com.computerworks.network;

import com.computerworks.ComputerWorks;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Status line text for the breadboard screen. */
public record BreadboardStatusPayload(String messageKey) implements CustomPacketPayload {
    public static final Type<BreadboardStatusPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "breadboard_status")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, BreadboardStatusPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeUtf(payload.messageKey, 128),
            buf -> new BreadboardStatusPayload(buf.readUtf(128))
    );

    public static java.util.function.Consumer<BreadboardStatusPayload> CLIENT_HANDLER = payload -> {
    };

    public static void handle(BreadboardStatusPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> CLIENT_HANDLER.accept(payload));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
