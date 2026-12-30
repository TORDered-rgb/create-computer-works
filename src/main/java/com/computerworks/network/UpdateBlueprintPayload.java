package com.computerworks.network;

import com.computerworks.ComputerWorks;
import com.computerworks.blueprint.BlueprintLimits;
import com.computerworks.blueprint.BlueprintText;
import com.computerworks.blueprint.ChipLayout;
import com.computerworks.menu.IcDraftingTableMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateBlueprintPayload(BlockPos pos, String name, byte[] layout) implements CustomPacketPayload {
    public static final Type<UpdateBlueprintPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "update_blueprint")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateBlueprintPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBlockPos(payload.pos);
                buf.writeUtf(payload.name, BlueprintText.NAME_LIMIT);
                buf.writeByteArray(payload.layout);
            },
            buf -> new UpdateBlueprintPayload(
                    buf.readBlockPos(),
                    buf.readUtf(BlueprintText.NAME_LIMIT),
                    buf.readByteArray(BlueprintLimits.MAX_BYTES)
            )
    );

    public static void handle(UpdateBlueprintPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> apply(context, payload.pos(), payload.name(), payload.layout()));
    }

    static void apply(IPayloadContext context, BlockPos pos, String name, byte[] layout) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (!(player.containerMenu instanceof IcDraftingTableMenu menu)) {
            return;
        }
        if (!menu.getBlockPos().equals(pos) || !menu.stillValid(player)) {
            return;
        }
        try {
            ChipLayout decoded = ChipLayout.fromBytes(layout);
            menu.applyBlueprint(name, decoded);
        } catch (RuntimeException exception) {
            ComputerWorks.LOGGER.warn("Rejected chip blueprint from {}: {}", player.getScoreboardName(), exception.getMessage());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
