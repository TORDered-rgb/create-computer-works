package com.computerworks.mixin;

import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlockEntity;
import org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.computerworks.client.DipChipMarkings;
import com.mojang.blaze3d.vertex.PoseStack;

import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.state.BlockState;

/** Draws compiled lid markings after Power Grid finishes the board components. */
@Mixin(CircuitBoardRenderer.class)
public abstract class CircuitBoardMarkingsMixin {
    @Inject(
            method = "renderSafe(Lorg/patryk3211/powergrid/circuits/circuitboard/CircuitBoardBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("RETURN"),
            remap = false
    )
    private void computerworks$lidMarkings(
            CircuitBoardBlockEntity board,
            float partialTicks,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay,
            CallbackInfo ci
    ) {
        if (board.getSchematic() == null) {
            return;
        }
        BlockState state = board.getBlockState();
        pose.pushPose();
        var stack = TransformStack.of(pose);
        stack.center();
        stack.rotateYDegrees(org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlock.getAngleY(state));
        stack.rotateXDegrees(org.patryk3211.powergrid.circuits.circuitboard.CircuitBoardBlock.getAngleX(state));
        stack.uncenter();
        DipChipMarkings.renderBoard(board, pose, buffers, light);
        pose.popPose();
    }
}
