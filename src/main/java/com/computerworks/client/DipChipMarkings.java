package com.computerworks.client;

import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;

import com.computerworks.blueprint.CompiledChip;
import com.computerworks.blueprint.CompiledChipCodec;
import com.computerworks.blueprint.LidMarkings;
import com.computerworks.powergrid.DipChipComponent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Lid markings on a DIP chip mounted on a Power Grid circuit board. */
public final class DipChipMarkings {
    private DipChipMarkings() {
    }

    public static void renderBoard(
            CircuitBoardBlockEntity board,
            PoseStack pose,
            MultiBufferSource buffers,
            int light
    ) {
        for (PlacedComponent placed : board.getSchematic().components()) {
            if (placed.destroyed || !(placed.component instanceof DipChipComponent dip)) {
                continue;
            }
            CompiledChip chip = chipOf(placed);
            if (chip == null || chip.markings().isEmpty()) {
                continue;
            }
            pose.pushPose();
            pose.translate(placed.x / 16f, org.patryk3211.powergrid.circuits.components.Component.BASE_Y, placed.y / 16f);
            renderLid(pose, buffers, light, dip, chip.markings());
            pose.popPose();
        }
    }

    public static void renderLid(PoseStack pose, MultiBufferSource buffers, int light, DipChipComponent dip, LidMarkings markings) {
        int pins = dip.pins();
        float left = LidAspect.BODY_MIN / 16f;
        float right = LidAspect.BODY_MAX_X / 16f;
        float top = LidAspect.BODY_MIN / 16f;
        float bottom = LidAspect.bodyMaxZ(pins) / 16f;
        float y = 2.14f / 16f;
        ResourceLocation texture = LidAtlas.texture(markings, pins);
        if (texture == null) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(RenderType.entityTranslucent(texture));
        var matrix = pose.last().pose();
        vertex(consumer, matrix, left, y, top, 0f, 0f, light);
        vertex(consumer, matrix, left, y, bottom, 0f, 1f, light);
        vertex(consumer, matrix, right, y, bottom, 1f, 1f, light);
        vertex(consumer, matrix, right, y, top, 1f, 0f, light);
    }

    private static void vertex(
            VertexConsumer consumer,
            org.joml.Matrix4f matrix,
            float x,
            float y,
            float z,
            float u,
            float v,
            int light
    ) {
        consumer.addVertex(matrix, x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(0f, 1f, 0f);
    }

    private static CompiledChip chipOf(PlacedComponent placed) {
        String program = placed.get(DipChipComponent.PROGRAM);
        if (program == null || program.isEmpty()) {
            return null;
        }
        try {
            return CompiledChipCodec.fromBase64(program);
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
