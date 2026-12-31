package com.computerworks.network;

import com.computerworks.ComputerWorks;
import com.computerworks.menu.IcDraftingTableMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Moves a chip blueprint between the player's inventory and the drafting table.
 * {@code inventoryIndex} is 0–35, or {@link #EXTRACT} to return the table blueprint.
 */
public record BlueprintSlotPayload(BlockPos pos, int inventoryIndex) implements CustomPacketPayload {
    public static final int EXTRACT = -1;

    public static final Type<BlueprintSlotPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "blueprint_slot")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintSlotPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBlockPos(payload.pos);
                buf.writeVarInt(payload.inventoryIndex);
            },
            buf -> new BlueprintSlotPayload(buf.readBlockPos(), buf.readVarInt())
    );

    public static void handle(BlueprintSlotPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> apply(context, payload.pos(), payload.inventoryIndex()));
    }

    private static void apply(IPayloadContext context, BlockPos pos, int inventoryIndex) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (!(player.containerMenu instanceof IcDraftingTableMenu menu) || !menu.stillValid(player) || !menu.getBlockPos().equals(pos)) {
            return;
        }
        if (inventoryIndex == EXTRACT) {
            menu.extractBlueprint(player);
            return;
        }
        menu.insertBlueprint(player, inventoryIndex);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
