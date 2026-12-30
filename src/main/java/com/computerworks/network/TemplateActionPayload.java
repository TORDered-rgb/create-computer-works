package com.computerworks.network;

import com.computerworks.ComputerWorks;
import com.computerworks.blueprint.BlueprintText;
import com.computerworks.blueprint.ChipTemplate;
import com.computerworks.blueprint.TemplateCodec;
import com.computerworks.blueprint.TemplateLibraryData;
import com.computerworks.menu.IcDraftingTableMenu;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client request against the player's template library.
 * {@code action}: 0 request, 1 save, 2 delete, 3 rename.
 */
public record TemplateActionPayload(int action, String id, String name, String description, byte[] body) implements CustomPacketPayload {
    public static final int REQUEST = 0;
    public static final int SAVE = 1;
    public static final int DELETE = 2;
    public static final int RENAME = 3;

    public static final Type<TemplateActionPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "template_action")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, TemplateActionPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeByte(payload.action);
                buf.writeUtf(payload.id, 64);
                buf.writeUtf(payload.name, BlueprintText.NAME_LIMIT);
                buf.writeUtf(payload.description, 160);
                buf.writeByteArray(payload.body);
            },
            buf -> new TemplateActionPayload(
                    buf.readUnsignedByte(),
                    buf.readUtf(64),
                    buf.readUtf(BlueprintText.NAME_LIMIT),
                    buf.readUtf(160),
                    buf.readByteArray(TemplateLibraryPayload.MAX_BYTES)
            )
    );

    public static void handle(TemplateActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!(player.containerMenu instanceof IcDraftingTableMenu menu) || !menu.stillValid(player)) {
                return;
            }
            TemplateLibraryData data = TemplateLibraryData.get(player.server);
            try {
                if (payload.action == SAVE) {
                    ChipTemplate template = TemplateCodec.read(payload.body).getFirst();
                    data.put(player.getUUID(), template);
                } else if (payload.action == DELETE) {
                    data.delete(player.getUUID(), payload.id);
                } else if (payload.action == RENAME) {
                    data.rename(player.getUUID(), payload.id, payload.name, payload.description);
                }
            } catch (RuntimeException exception) {
                ComputerWorks.LOGGER.warn("Rejected template action from {}: {}", player.getScoreboardName(), exception.getMessage());
            }
            PacketDistributor.sendToPlayer(player, new TemplateLibraryPayload(data.bytes(player.getUUID())));
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
