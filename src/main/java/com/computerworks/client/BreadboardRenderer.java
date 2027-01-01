package com.computerworks.client;

import com.computerworks.block.BreadboardBlock;
import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardJumper;
import com.computerworks.breadboard.BreadboardMount;
import com.computerworks.breadboard.BreadboardSpec;
import com.computerworks.breadboard.JumperCrossing;
import com.computerworks.breadboard.PlacedChip;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** Draws the small board, seated DIP bodies, and jumper lines. Crossed jumpers arch over. */
public class BreadboardRenderer implements BlockEntityRenderer<BreadboardBlockEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("computerworks", "textures/block/breadboard_top.png");

    public BreadboardRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BreadboardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = board.getBlockState();
        Direction attach = state.getValue(BreadboardBlock.ATTACH);
        Direction facing = state.getValue(BreadboardBlock.FACING);
        pose.pushPose();
        orient(pose, attach, facing, board.offsetU(), board.offsetV());
        float length = BreadboardMount.LENGTH / 16.0F;
        float width = BreadboardMount.WIDTH / 16.0F;
        float thick = 0.5F / 16.0F;
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        quad(solid, pose, 0, thick, 0, length, thick, width, light);
        for (PlacedChip chip : board.state().chips()) {
            float x0 = chip.anchorCol() / (float) BreadboardSpec.COLS * length;
            float x1 = (chip.anchorCol() + chip.packagePins() / 2) / (float) BreadboardSpec.COLS * length;
            box(buffers, pose, x0, thick, width * 0.25F, x1, thick + 0.04F, width * 0.75F, 0xFF1A1A1A, light);
        }
        for (BreadboardJumper jumper : board.state().jumpers()) {
            int level = JumperCrossing.overlapLevel(board.state().jumpers(), jumper);
            float ax = (BreadboardSpec.col(jumper.from()) + 0.5F) / BreadboardSpec.COLS * length;
            float az = railZ(jumper.from(), width);
            float bx = (BreadboardSpec.col(jumper.to()) + 0.5F) / BreadboardSpec.COLS * length;
            float bz = railZ(jumper.to(), width);
            float y = thick + 0.02F + level * 0.03F;
            int color = BreadboardJumper.COLORS[jumper.color()];
            if (level <= 0) {
                line(buffers, pose, ax, thick + 0.02F, az, bx, thick + 0.02F, bz, color, light);
            } else {
                float mx = (ax + bx) / 2.0F;
                float mz = (az + bz) / 2.0F;
                line(buffers, pose, ax, thick + 0.02F, az, mx, y, mz, color, light);
                line(buffers, pose, mx, y, mz, bx, thick + 0.02F, bz, color, light);
            }
        }
        pose.popPose();
    }

    private static float railZ(int hole, float width) {
        if (!BreadboardSpec.terminal(hole)) {
            int rail = BreadboardSpec.rail(hole);
            return rail <= BreadboardSpec.RAIL_TOP_MINUS ? width * 0.15F : width * 0.85F;
        }
        return BreadboardSpec.row(hole) <= BreadboardSpec.ROW_E ? width * 0.38F : width * 0.62F;
    }

    private static void orient(PoseStack pose, Direction attach, Direction facing, int u, int v) {
        pose.translate(u / 16.0, 0, v / 16.0);
        if (attach == Direction.UP) {
            if (facing.getAxis() == Direction.Axis.Z) {
                pose.translate(0, 0, 0);
            }
            return;
        }
        if (attach == Direction.NORTH) {
            pose.translate(0, v / 16.0, 1);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
        }
    }

    private static void quad(VertexConsumer consumer, PoseStack pose, float x0, float y, float z0, float x1, float y1, float z1, int light) {
        var matrix = pose.last();
        consumer.addVertex(matrix, x0, y, z0).setColor(255, 255, 255, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x0, y, z1).setColor(255, 255, 255, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y, z1).setColor(255, 255, 255, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y, z0).setColor(255, 255, 255, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
    }

    private static void box(MultiBufferSource buffers, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(TEXTURE));
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        var matrix = pose.last();
        consumer.addVertex(matrix, x0, y1, z0).setColor(r, g, b, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x0, y1, z1).setColor(r, g, b, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y1, z0).setColor(r, g, b, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
    }

    private static void line(MultiBufferSource buffers, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.lines());
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        var matrix = pose.last();
        consumer.addVertex(matrix, x0, y0, z0).setColor(r, g, b, 255).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, 255).setNormal(matrix, 0, 1, 0);
    }
}
