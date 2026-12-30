package com.computerworks.network;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.computerworks.ComputerWorks;
import com.computerworks.blueprint.BlueprintLimits;
import com.computerworks.blueprint.BlueprintText;
import com.computerworks.blueprint.ChipTemplate;
import com.computerworks.blueprint.TemplateCodec;
import com.computerworks.blueprint.TemplateLibraryData;
import com.computerworks.menu.IcDraftingTableMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * One slice of a serverbound blueprint or template upload that would exceed the
 * 32767-byte custom payload limit.
 */
public record UploadChunkPayload(
        byte kind,
        BlockPos pos,
        String name,
        int transferId,
        int index,
        int count,
        byte[] chunk
) implements CustomPacketPayload {
    public static final byte BLUEPRINT = 0;
    public static final byte TEMPLATE = 1;

    public static final Type<UploadChunkPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "upload_chunk")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, UploadChunkPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeByte(payload.kind);
                buf.writeBlockPos(payload.pos);
                buf.writeUtf(payload.name, BlueprintText.NAME_LIMIT);
                buf.writeVarInt(payload.transferId);
                buf.writeVarInt(payload.index);
                buf.writeVarInt(payload.count);
                buf.writeByteArray(payload.chunk);
            },
            buf -> new UploadChunkPayload(
                    buf.readByte(),
                    buf.readBlockPos(),
                    buf.readUtf(BlueprintText.NAME_LIMIT),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readByteArray(BlueprintLimits.CHUNK_BYTES)
            )
    );

    private static final Map<UUID, Assembly> PENDING = new ConcurrentHashMap<>();

    public static void handle(UploadChunkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> accept(payload, context));
    }

    private static void accept(UploadChunkPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (!(player.containerMenu instanceof IcDraftingTableMenu menu) || !menu.stillValid(player)) {
            return;
        }
        if (!menu.getBlockPos().equals(payload.pos())) {
            return;
        }
        if (payload.count() < 1 || payload.count() > BlueprintLimits.chunkCount(BlueprintLimits.MAX_BYTES)
                || payload.index() < 0 || payload.index() >= payload.count()
                || payload.chunk().length == 0 || payload.chunk().length > BlueprintLimits.CHUNK_BYTES) {
            return;
        }
        Assembly assembly = PENDING.compute(player.getUUID(), (id, current) -> {
            if (current == null || current.transferId != payload.transferId() || current.kind != payload.kind()) {
                return new Assembly(payload.kind(), payload.transferId(), payload.name(), payload.count());
            }
            return current;
        });
        if (!assembly.put(payload.index(), payload.chunk())) {
            PENDING.remove(player.getUUID());
            return;
        }
        if (!assembly.complete()) {
            return;
        }
        PENDING.remove(player.getUUID());
        byte[] body = assembly.join();
        if (payload.kind() == BLUEPRINT) {
            UpdateBlueprintPayload.apply(context, payload.pos(), payload.name(), body);
        } else if (payload.kind() == TEMPLATE) {
            saveTemplate(player, body);
        }
    }

    private static void saveTemplate(ServerPlayer player, byte[] body) {
        try {
            ChipTemplate template = TemplateCodec.read(body).getFirst();
            TemplateLibraryData data = TemplateLibraryData.get(player.server);
            data.put(player.getUUID(), template);
            PacketDistributor.sendToPlayer(player, new TemplateLibraryPayload(data.bytes(player.getUUID())));
        } catch (RuntimeException exception) {
            ComputerWorks.LOGGER.warn("Rejected template upload from {}: {}", player.getScoreboardName(), exception.getMessage());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static final class Assembly {
        private final byte kind;
        private final int transferId;
        private final String name;
        private final byte[][] chunks;
        private int filled;
        private int bytes;

        private Assembly(byte kind, int transferId, String name, int count) {
            this.kind = kind;
            this.transferId = transferId;
            this.name = name;
            this.chunks = new byte[count][];
        }

        private boolean put(int index, byte[] chunk) {
            if (chunks[index] != null) {
                return chunks[index].length == chunk.length;
            }
            if (bytes + chunk.length > BlueprintLimits.MAX_BYTES) {
                return false;
            }
            chunks[index] = chunk;
            filled++;
            bytes += chunk.length;
            return true;
        }

        private boolean complete() {
            return filled == chunks.length;
        }

        private byte[] join() {
            byte[] body = new byte[bytes];
            int at = 0;
            for (byte[] chunk : chunks) {
                System.arraycopy(chunk, 0, body, at, chunk.length);
                at += chunk.length;
            }
            return body;
        }
    }
}
