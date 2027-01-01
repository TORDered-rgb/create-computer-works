package com.computerworks.client;

import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardGrid;
import com.computerworks.breadboard.BreadboardJumper;
import com.computerworks.breadboard.BreadboardMount;
import com.computerworks.breadboard.BreadboardSpec;
import com.computerworks.breadboard.CrossJumper;
import com.computerworks.breadboard.JumperCrossing;
import com.computerworks.breadboard.PlacedChip;
import com.computerworks.breadboard.PlacedPart;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** Draws each board from {@link BreadboardGrid}, the same hole layout as the texture. */
public class BreadboardRenderer implements BlockEntityRenderer<BreadboardBlockEntity> {
    private static final ResourceLocation TOP = ResourceLocation.fromNamespaceAndPath("computerworks", "textures/block/breadboard_top.png");
    private static final ResourceLocation SIDE = ResourceLocation.fromNamespaceAndPath("computerworks", "textures/block/breadboard_side.png");

    public BreadboardRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BreadboardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        for (BreadboardBlockEntity.MountedBoard mounted : board.boards()) {
            pose.pushPose();
            orient(pose, mounted);
            drawBoard(mounted, buffers, pose, light);
            pose.popPose();
        }
        for (CrossJumper link : board.links()) {
            BreadboardBlockEntity.MountedBoard a = board.board(link.boardA());
            BreadboardBlockEntity.MountedBoard b = board.board(link.boardB());
            if (a == null || b == null) {
                continue;
            }
            float[] pa = worldHole(a, link.holeA());
            float[] pb = worldHole(b, link.holeB());
            strip(buffers, pose, pa[0], pa[1], pa[2], pb[0], pb[1], pb[2], BreadboardJumper.COLORS[link.color()], light);
        }
    }

    private static void orient(PoseStack pose, BreadboardBlockEntity.MountedBoard mounted) {
        BreadboardMount.Box box = mounted.box();
        boolean lengthX = lengthAlongX(mounted);
        float length = BreadboardMount.LENGTH / 16.0F;
        float width = BreadboardMount.WIDTH / 16.0F;
        float thick = BreadboardMount.THICKNESS / 16.0F;
        if (mounted.attach == Direction.UP) {
            if (lengthX) {
                pose.translate(box.x0() / 16.0, box.y0() / 16.0, box.z0() / 16.0);
            } else {
                pose.translate(box.x1() / 16.0, box.y0() / 16.0, box.z0() / 16.0);
                pose.mulPose(Axis.YP.rotationDegrees(90));
            }
            return;
        }
        if (mounted.attach == Direction.DOWN) {
            pose.translate(box.x0() / 16.0, box.y1() / 16.0, box.z0() / 16.0);
            pose.mulPose(Axis.XP.rotationDegrees(180));
            return;
        }
        // Walls: local +Y points out of the wall, local +X follows the long side.
        if (mounted.attach == Direction.SOUTH) {
            pose.translate(box.x0() / 16.0, box.y0() / 16.0, box.z1() / 16.0);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
        } else if (mounted.attach == Direction.NORTH) {
            pose.translate(box.x0() / 16.0, box.y0() / 16.0, box.z0() / 16.0);
            pose.mulPose(Axis.XP.rotationDegrees(90));
        } else if (mounted.attach == Direction.EAST) {
            pose.translate(box.x1() / 16.0, box.y0() / 16.0, box.z0() / 16.0);
            pose.mulPose(Axis.ZP.rotationDegrees(90));
        } else {
            pose.translate(box.x0() / 16.0, box.y0() / 16.0, box.z0() / 16.0);
            pose.mulPose(Axis.ZP.rotationDegrees(-90));
        }
        if (!lengthX && mounted.attach.getAxis() == Direction.Axis.Z) {
            pose.mulPose(Axis.YP.rotationDegrees(90));
        }
        // silence unused locals kept for readability of the board size
        if (length < 0 || width < 0 || thick < 0) {
            pose.translate(0, 0, 0);
        }
    }

    private static void drawBoard(BreadboardBlockEntity.MountedBoard mounted, MultiBufferSource buffers, PoseStack pose, int light) {
        float length = BreadboardMount.LENGTH / 16.0F;
        float width = BreadboardMount.WIDTH / 16.0F;
        float thick = BreadboardMount.THICKNESS / 16.0F;
        top(buffers, pose, length, thick, width, light);
        wall(buffers, pose, 0, 0, 0, length, thick, 0, light, 0, 0, -1);
        wall(buffers, pose, length, 0, width, 0, thick, width, light, 0, 0, 1);
        wall(buffers, pose, 0, 0, width, 0, thick, 0, light, -1, 0, 0);
        wall(buffers, pose, length, 0, 0, length, thick, width, light, 1, 0, 0);

        for (PlacedChip chip : mounted.state.chips()) {
            drawDip(buffers, pose, chip.anchorCol(), chip.packagePins(), 0xFF1A1A1A, light, false, 0);
        }
        for (PlacedPart part : mounted.state.parts()) {
            if (part.kind() == PlacedPart.Kind.SLIDE) {
                drawSlide(buffers, pose, part, light);
            } else {
                drawDip(buffers, pose, BreadboardSpec.col(part.hole()), part.packagePins(), 0xFFB02020, light, true, part.levers());
            }
        }
        for (BreadboardJumper jumper : mounted.state.jumpers()) {
            int level = JumperCrossing.overlapLevel(mounted.state.jumpers(), jumper);
            float[] a = localHole(jumper.from());
            float[] b = localHole(jumper.to());
            int color = BreadboardJumper.COLORS[jumper.color()];
            float lift = level * 0.015F;
            if (level <= 0) {
                strip(buffers, pose, a[0], a[1], a[2], b[0], b[1], b[2], color, light);
            } else {
                float mx = (a[0] + b[0]) / 2.0F;
                float mz = (a[2] + b[2]) / 2.0F;
                strip(buffers, pose, a[0], a[1], a[2], mx, a[1] + lift, mz, color, light);
                strip(buffers, pose, mx, a[1] + lift, mz, b[0], b[1], b[2], color, light);
            }
        }
    }

    private static void drawDip(MultiBufferSource buffers, PoseStack pose, int anchorCol, int pins, int color, int light, boolean levers, int leverBits) {
        if (pins < 2) {
            return;
        }
        int half = pins / 2;
        float[] a = localHole(BreadboardSpec.terminalHole(anchorCol, BreadboardSpec.ROW_E));
        float[] b = localHole(BreadboardSpec.terminalHole(anchorCol + half - 1, BreadboardSpec.ROW_F));
        float thick = BreadboardMount.THICKNESS / 16.0F;
        float y = thick + 0.012F;
        quad(buffers, pose, Math.min(a[0], b[0]), y, Math.min(a[2], b[2]), Math.max(a[0], b[0]), y, Math.max(a[2], b[2]), color, light);
        for (int i = 0; i < half; i++) {
            pin(buffers, pose, localHole(BreadboardSpec.terminalHole(anchorCol + i, BreadboardSpec.ROW_E)), y, light);
            pin(buffers, pose, localHole(BreadboardSpec.terminalHole(anchorCol + i, BreadboardSpec.ROW_F)), y, light);
            if (levers) {
                float[] e = localHole(BreadboardSpec.terminalHole(anchorCol + i, BreadboardSpec.ROW_E));
                float[] f = localHole(BreadboardSpec.terminalHole(anchorCol + i, BreadboardSpec.ROW_F));
                float shift = (leverBits & (1 << i)) != 0 ? 0.006F : -0.006F;
                quad(buffers, pose, (e[0] + f[0]) / 2 - 0.005F, y + 0.012F, (e[2] + f[2]) / 2 - 0.005F + shift,
                        (e[0] + f[0]) / 2 + 0.005F, y + 0.012F, (e[2] + f[2]) / 2 + 0.005F + shift, 0xFFF2F2F2, light);
            }
        }
    }

    private static void drawSlide(MultiBufferSource buffers, PoseStack pose, PlacedPart part, int light) {
        int[] holes = part.holes();
        if (holes == null) {
            return;
        }
        float[] a = localHole(holes[0]);
        float[] c = localHole(holes[2]);
        float y = BreadboardMount.THICKNESS / 16.0F + 0.012F;
        quad(buffers, pose, Math.min(a[0], c[0]) - 0.008F, y, a[2] - 0.01F, Math.max(a[0], c[0]) + 0.008F, y, a[2] + 0.01F, 0xFFB0B4BA, light);
        float[] lever = localHole(holes[part.leverOn(0) ? 2 : 0]);
        quad(buffers, pose, lever[0] - 0.006F, y + 0.01F, lever[2] - 0.006F, lever[0] + 0.006F, y + 0.01F, lever[2] + 0.006F, 0xFF101010, light);
    }

    private static void pin(MultiBufferSource buffers, PoseStack pose, float[] hole, float y, int light) {
        quad(buffers, pose, hole[0] - 0.004F, y, hole[2] - 0.004F, hole[0] + 0.004F, y, hole[2] + 0.004F, 0xFFC8C8C8, light);
    }

    private static float[] localHole(int hole) {
        float length = BreadboardMount.LENGTH / 16.0F;
        float width = BreadboardMount.WIDTH / 16.0F;
        float y = BreadboardMount.THICKNESS / 16.0F + 0.004F;
        return new float[] {BreadboardGrid.along(hole) * length, y, BreadboardGrid.across(hole) * width};
    }

    private static float[] worldHole(BreadboardBlockEntity.MountedBoard mounted, int hole) {
        float[] local = localHole(hole);
        BreadboardMount.Box box = mounted.box();
        boolean lengthX = lengthAlongX(mounted);
        if (mounted.attach == Direction.UP) {
            if (lengthX) {
                return new float[] {(float) box.x0() / 16.0F + local[0], (float) box.y1() / 16.0F + 0.004F, (float) box.z0() / 16.0F + local[2]};
            }
            return new float[] {(float) box.x1() / 16.0F - local[2], (float) box.y1() / 16.0F + 0.004F, (float) box.z0() / 16.0F + local[0]};
        }
        return new float[] {(float) (box.x0() + box.x1()) / 32.0F, (float) (box.y0() + box.y1()) / 32.0F, (float) (box.z0() + box.z1()) / 32.0F};
    }

    private static boolean lengthAlongX(BreadboardBlockEntity.MountedBoard mounted) {
        if (mounted.attach.getAxis() == Direction.Axis.Y) {
            return mounted.facing.getAxis() == Direction.Axis.X;
        }
        return BreadboardMount.alongU(mounted.attach, mounted.facing) == (mounted.attach.getAxis() == Direction.Axis.Z);
    }

    private static void top(MultiBufferSource buffers, PoseStack pose, float length, float y, float width, int light) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(TOP));
        var matrix = pose.last();
        // U runs along the long side, V across the short side. No stretch: board aspect matches the texture.
        consumer.addVertex(matrix, 0, y, 0).setColor(255, 255, 255, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, 0, y, width).setColor(255, 255, 255, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, length, y, width).setColor(255, 255, 255, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, length, y, 0).setColor(255, 255, 255, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
    }

    private static void wall(MultiBufferSource buffers, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int light, float nx, float ny, float nz) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(SIDE));
        var matrix = pose.last();
        consumer.addVertex(matrix, x0, y0, z0).setColor(255, 255, 255, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, nx, ny, nz);
        consumer.addVertex(matrix, x0, y1, z0).setColor(255, 255, 255, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, nx, ny, nz);
        consumer.addVertex(matrix, x1, y1, z1).setColor(255, 255, 255, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, nx, ny, nz);
        consumer.addVertex(matrix, x1, y0, z1).setColor(255, 255, 255, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, nx, ny, nz);
    }

    private static void quad(MultiBufferSource buffers, PoseStack pose, float x0, float y, float z0, float x1, float y1, float z1, int color, int light) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(SIDE));
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        var matrix = pose.last();
        consumer.addVertex(matrix, x0, y, z0).setColor(r, g, b, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x0, y, z1).setColor(r, g, b, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y1, z0).setColor(r, g, b, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y1, z0).setColor(r, g, b, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, -1, 0);
        consumer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, -1, 0);
        consumer.addVertex(matrix, x0, y, z1).setColor(r, g, b, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, -1, 0);
        consumer.addVertex(matrix, x0, y, z0).setColor(r, g, b, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, -1, 0);
    }

    private static void strip(MultiBufferSource buffers, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        float px = len < 1.0E-4F ? 0.004F : -dz / len * 0.004F;
        float pz = len < 1.0E-4F ? 0.004F : dx / len * 0.004F;
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(SIDE));
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        var matrix = pose.last();
        // Both windings, so the strip stays visible from above.
        vertex(consumer, matrix, x0 + px, y0, z0 + pz, r, g, b, light);
        vertex(consumer, matrix, x1 + px, y1, z1 + pz, r, g, b, light);
        vertex(consumer, matrix, x1 - px, y1, z1 - pz, r, g, b, light);
        vertex(consumer, matrix, x0 - px, y0, z0 - pz, r, g, b, light);
        vertex(consumer, matrix, x0 - px, y0, z0 - pz, r, g, b, light);
        vertex(consumer, matrix, x1 - px, y1, z1 - pz, r, g, b, light);
        vertex(consumer, matrix, x1 + px, y1, z1 + pz, r, g, b, light);
        vertex(consumer, matrix, x0 + px, y0, z0 + pz, r, g, b, light);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose matrix, float x, float y, float z, int r, int g, int b, int light) {
        consumer.addVertex(matrix, x, y, z).setColor(r, g, b, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
    }
}
