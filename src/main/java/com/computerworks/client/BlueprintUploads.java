package com.computerworks.client;

import com.computerworks.blueprint.BlueprintLimits;
import com.computerworks.network.TemplateActionPayload;
import com.computerworks.network.UpdateBlueprintPayload;
import com.computerworks.network.UploadChunkPayload;

import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.PacketDistributor;

/** Sends a blueprint or template, splitting it when one serverbound packet would be too large. */
public final class BlueprintUploads {
    private static int nextTransfer = 1;

    private BlueprintUploads() {
    }

    public static void sendBlueprint(BlockPos pos, String name, byte[] layout) {
        if (layout.length <= BlueprintLimits.SERVERBOUND_DIRECT) {
            PacketDistributor.sendToServer(new UpdateBlueprintPayload(pos, name, layout));
            return;
        }
        sendChunks(UploadChunkPayload.BLUEPRINT, pos, name, layout);
    }

    public static void sendTemplate(BlockPos pos, String id, String name, String description, byte[] body) {
        if (body.length <= BlueprintLimits.SERVERBOUND_DIRECT) {
            PacketDistributor.sendToServer(new TemplateActionPayload(TemplateActionPayload.SAVE, id, name, description, body));
            return;
        }
        sendChunks(UploadChunkPayload.TEMPLATE, pos, name, body);
    }

    private static void sendChunks(byte kind, BlockPos pos, String name, byte[] body) {
        int transfer = nextTransfer++;
        int count = BlueprintLimits.chunkCount(body.length);
        for (int index = 0; index < count; index++) {
            int from = index * BlueprintLimits.CHUNK_BYTES;
            int to = Math.min(body.length, from + BlueprintLimits.CHUNK_BYTES);
            byte[] chunk = new byte[to - from];
            System.arraycopy(body, from, chunk, 0, chunk.length);
            PacketDistributor.sendToServer(new UploadChunkPayload(kind, pos, name, transfer, index, count, chunk));
        }
    }
}
