package com.computerworks.network;

import java.util.function.Consumer;

import com.computerworks.ComputerWorks;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Compile outcome shown on the drafting-table status line. */
public record CompileResultPayload(boolean ok, String messageKey, int packagePins) implements CustomPacketPayload {
    public static Consumer<CompileResultPayload> CLIENT_HANDLER = payload -> {
    };

    public static final Type<CompileResultPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "compile_result")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CompileResultPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBoolean(payload.ok);
                buf.writeUtf(payload.messageKey, 128);
                buf.writeVarInt(payload.packagePins);
            },
            buf -> new CompileResultPayload(buf.readBoolean(), buf.readUtf(128), buf.readVarInt())
    );

    public static void handle(CompileResultPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> CLIENT_HANDLER.accept(payload));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
