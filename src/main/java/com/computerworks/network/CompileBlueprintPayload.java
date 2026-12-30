package com.computerworks.network;

import com.computerworks.ComputerWorks;
import com.computerworks.menu.IcDraftingTableMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Compiles the blueprint currently in the drafting table. */
public record CompileBlueprintPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<CompileBlueprintPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "compile_blueprint")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CompileBlueprintPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeBlockPos(payload.pos),
            buf -> new CompileBlueprintPayload(buf.readBlockPos())
    );

    public static void handle(CompileBlueprintPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> compile(context, payload.pos()));
    }

    private static void compile(IPayloadContext context, BlockPos pos) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (!(player.containerMenu instanceof IcDraftingTableMenu menu) || !menu.stillValid(player) || !menu.getBlockPos().equals(pos)) {
            return;
        }
        IcDraftingTableMenu.CompileOutcome outcome = menu.compileBlueprint();
        PacketDistributor.sendToPlayer(player, new CompileResultPayload(outcome.ok(), outcome.messageKey(), outcome.packagePins()));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
