package com.computerworks.client;

import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardJumper;
import com.computerworks.breadboard.BreadboardMount;
import com.computerworks.breadboard.BreadboardSpec;
import com.computerworks.breadboard.CrossJumper;
import com.computerworks.breadboard.JumperCrossing;
import com.computerworks.breadboard.PlacedChip;
import com.computerworks.breadboard.PlacedPart;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** Draws each board in the block, seated parts, and jumper strips. */
public class BreadboardRenderer implements BlockEntityRenderer<BreadboardBlockEntity> {
    private static final ResourceLocation TOP = ResourceLocation.fromNamespaceAndPath("computerworks", "textures/block/breadboard_top.png");
    private static final ResourceLocation SIDE = ResourceLocation.fromNamespaceAndPath("computerworks", "textures/block/breadboard_side.png");
    private static final ResourceLocation BOTTOM = ResourceLocation.fromNamespaceAndPath("computerworks", "textures/block/breadboard_bottom.png");

    public BreadboardRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BreadboardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        for (BreadboardBlockEntity.MountedBoard mounted : board.boards()) {
            drawBoard(mounted, buffers, pose, light);
        }
        for (CrossJumper link : board.links()) {
            BreadboardBlockEntity.MountedBoard a = board.board(link.boardA());
            BreadboardBlockEntity.MountedBoard b = board.board(link.boardB());
            if (a == null || b == null) {
                continue;
            }
            float[] pa = holePoint(a, link.holeA());
            float[] pb = holePoint(b, link.holeB());
            strip(buffers, pose, pa[0], pa[1], pa[2], pb[0], pb[1] + 0.04F, pb[2], BreadboardJumper.COLORS[link.color()], light);
        }
    }

    private static void drawBoard(BreadboardBlockEntity.MountedBoard mounted, MultiBufferSource buffers, PoseStack pose, int light) {
        BreadboardMount.Box box = mounted.box();
        float x0 = (float) box.x0() / 16.0F;
        float y0 = (float) box.y0() / 16.0F;
        float z0 = (float) box.z0() / 16.0F;
        float x1 = (float) box.x1() / 16.0F;
        float y1 = (float) box.y1() / 16.0F;
        float z1 = (float) box.z1() / 16.0F;
        face(buffers, pose, TOP, x0, y1, z0, x1, y1, z1, light, 0, 1, 0);
        face(buffers, pose, BOTTOM, x0, y0, z1, x1, y0, z0, light, 0, -1, 0);
        wall(buffers, pose, x0, y0, z0, x1, y1, z0, light);
        wall(buffers, pose, x0, y0, z1, x1, y1, z1, light);
        wallX(buffers, pose, x0, y0, z0, y1, z1, light);
        wallX(buffers, pose, x1, y0, z0, y1, z1, light);

        boolean lengthX = mounted.facing.getAxis() == Direction.Axis.X || (mounted.attach.getAxis() != Direction.Axis.Y && BreadboardMount.alongU(mounted.attach, mounted.facing) && mounted.attach.getAxis() == Direction.Axis.Z);
        // Floor: length follows facing. Walls: length follows the horizontal U axis when alongU.
        lengthX = lengthAlongX(mounted);

        for (PlacedChip chip : mounted.state.chips()) {
            drawDip(mounted, buffers, pose, chip.anchorCol(), chip.packagePins(), 0xFF1A1A1A, light, lengthX, false, 0);
        }
        for (PlacedPart part : mounted.state.parts()) {
            if (part.kind() == PlacedPart.Kind.SLIDE) {
                drawSlide(mounted, buffers, pose, part, light, lengthX);
            } else {
                drawDip(mounted, buffers, pose, BreadboardSpec.col(part.hole()), part.packagePins(), 0xFFB02020, light, lengthX, true, part.levers());
            }
        }
        for (BreadboardJumper jumper : mounted.state.jumpers()) {
            int level = JumperCrossing.overlapLevel(mounted.state.jumpers(), jumper);
            float[] a = holePoint(mounted, jumper.from());
            float[] b = holePoint(mounted, jumper.to());
            int color = BreadboardJumper.COLORS[jumper.color()];
            float lift = 0.012F + level * 0.02F;
            if (level <= 0) {
                strip(buffers, pose, a[0], a[1], a[2], b[0], b[1], b[2], color, light);
            } else {
                float mx = (a[0] + b[0]) / 2.0F;
                float my = (a[1] + b[1]) / 2.0F + lift;
                float mz = (a[2] + b[2]) / 2.0F;
                strip(buffers, pose, a[0], a[1], a[2], mx, my, mz, color, light);
                strip(buffers, pose, mx, my, mz, b[0], b[1], b[2], color, light);
            }
        }
    }

    private static boolean lengthAlongX(BreadboardBlockEntity.MountedBoard mounted) {
        if (mounted.attach.getAxis() == Direction.Axis.Y) {
            return mounted.facing.getAxis() == Direction.Axis.X;
        }
        return BreadboardMount.alongU(mounted.attach, mounted.facing) && mounted.attach.getAxis() == Direction.Axis.Z
                || !BreadboardMount.alongU(mounted.attach, mounted.facing) && mounted.attach.getAxis() == Direction.Axis.X;
    }

    private static void drawDip(
            BreadboardBlockEntity.MountedBoard mounted,
            MultiBufferSource buffers,
            PoseStack pose,
            int anchorCol,
            int pins,
            int color,
            int light,
            boolean lengthX,
            boolean levers,
            int leverBits
    ) {
        if (pins < 2) {
            return;
        }
        int half = pins / 2;
        float[] a = holePoint(mounted, BreadboardSpec.terminalHole(anchorCol, BreadboardSpec.ROW_E));
        float[] b = holePoint(mounted, BreadboardSpec.terminalHole(anchorCol + half - 1, BreadboardSpec.ROW_F));
        float x0 = Math.min(a[0], b[0]);
        float x1 = Math.max(a[0], b[0]);
        float z0 = Math.min(a[2], b[2]);
        float z1 = Math.max(a[2], b[2]);
        float y = Math.max(a[1], b[1]) + 0.01F;
        // Body sits between the E and F rows and spans the occupied columns.
        box(buffers, pose, x0, y, z0, x1, y + 0.035F, z1, color, light);
        for (int i = 0; i < half; i++) {
            float[] e = holePoint(mounted, BreadboardSpec.terminalHole(anchorCol + i, BreadboardSpec.ROW_E));
            float[] f = holePoint(mounted, BreadboardSpec.terminalHole(anchorCol + i, BreadboardSpec.ROW_F));
            pin(buffers, pose, e, y, light);
            pin(buffers, pose, f, y, light);
            if (levers) {
                boolean on = (leverBits & (1 << i)) != 0;
                float lx = (e[0] + f[0]) / 2.0F;
                float lz = (e[2] + f[2]) / 2.0F;
                float shift = on ? 0.008F : -0.008F;
                box(buffers, pose, lx - 0.006F, y + 0.035F, lz - 0.006F + (lengthX ? 0 : shift), lx + 0.006F, y + 0.05F, lz + 0.006F + (lengthX ? shift : 0), 0xFFF2F2F2, light);
            }
        }
    }

    private static void drawSlide(BreadboardBlockEntity.MountedBoard mounted, MultiBufferSource buffers, PoseStack pose, PlacedPart part, int light, boolean lengthX) {
        int[] holes = part.holes();
        if (holes == null) {
            return;
        }
        float[] a = holePoint(mounted, holes[0]);
        float[] c = holePoint(mounted, holes[2]);
        float y = a[1] + 0.012F;
        box(buffers, pose, Math.min(a[0], c[0]) - 0.01F, y, Math.min(a[2], c[2]) - 0.01F, Math.max(a[0], c[0]) + 0.01F, y + 0.03F, Math.max(a[2], c[2]) + 0.01F, 0xFFB0B4BA, light);
        float[] mid = holePoint(mounted, holes[part.leverOn(0) ? 2 : 0]);
        box(buffers, pose, mid[0] - 0.008F, y + 0.03F, mid[2] - 0.008F, mid[0] + 0.008F, y + 0.045F, mid[2] + 0.008F, 0xFF101010, light);
    }

    private static void pin(MultiBufferSource buffers, PoseStack pose, float[] hole, float y, int light) {
        box(buffers, pose, hole[0] - 0.004F, hole[1], hole[2] - 0.004F, hole[0] + 0.004F, y, hole[2] + 0.004F, 0xFFC8C8C8, light);
    }

    /** World position of a hole center, in block units. */
    static float[] holePoint(BreadboardBlockEntity.MountedBoard mounted, int hole) {
        BreadboardMount.Box box = mounted.box();
        boolean lengthX = lengthAlongX(mounted);
        float along = (BreadboardSpec.col(hole) + 0.5F) / BreadboardSpec.COLS;
        float across = across(hole);
        float x;
        float y;
        float z;
        float yTop = (float) box.y1() / 16.0F + 0.004F;
        if (mounted.attach == Direction.UP || mounted.attach == Direction.DOWN) {
            if (lengthX) {
                x = (float) box.x0() / 16.0F + along * BreadboardMount.LENGTH / 16.0F;
                z = (float) box.z0() / 16.0F + across * BreadboardMount.WIDTH / 16.0F;
            } else {
                z = (float) box.z0() / 16.0F + along * BreadboardMount.LENGTH / 16.0F;
                x = (float) box.x0() / 16.0F + across * BreadboardMount.WIDTH / 16.0F;
            }
            y = mounted.attach == Direction.UP ? yTop : (float) box.y0() / 16.0F - 0.004F;
        } else if (mounted.attach.getAxis() == Direction.Axis.Z) {
            x = (float) box.x0() / 16.0F + (lengthX ? along * BreadboardMount.LENGTH : across * BreadboardMount.WIDTH) / 16.0F;
            y = (float) box.y0() / 16.0F + (lengthX ? across * BreadboardMount.WIDTH : along * BreadboardMount.LENGTH) / 16.0F;
            z = mounted.attach == Direction.SOUTH ? (float) box.z1() / 16.0F + 0.004F : (float) box.z0() / 16.0F - 0.004F;
        } else {
            z = (float) box.z0() / 16.0F + (lengthX ? across * BreadboardMount.WIDTH : along * BreadboardMount.LENGTH) / 16.0F;
            y = (float) box.y0() / 16.0F + (lengthX ? along * BreadboardMount.LENGTH : across * BreadboardMount.WIDTH) / 16.0F;
            x = mounted.attach == Direction.EAST ? (float) box.x1() / 16.0F + 0.004F : (float) box.x0() / 16.0F - 0.004F;
        }
        return new float[] {x, y, z};
    }

    private static float across(int hole) {
        if (!BreadboardSpec.terminal(hole)) {
            int rail = BreadboardSpec.rail(hole);
            return switch (rail) {
                case BreadboardSpec.RAIL_TOP_PLUS -> 0.08F;
                case BreadboardSpec.RAIL_TOP_MINUS -> 0.18F;
                case BreadboardSpec.RAIL_BOTTOM_PLUS -> 0.82F;
                default -> 0.92F;
            };
        }
        int row = BreadboardSpec.row(hole);
        if (row <= BreadboardSpec.ROW_E) {
            return 0.28F + row * 0.04F;
        }
        return 0.56F + (row - BreadboardSpec.ROW_F) * 0.04F;
    }

    private static void face(MultiBufferSource buffers, PoseStack pose, ResourceLocation texture, float x0, float y, float z0, float x1, float y1, float z1, int light, float nx, float ny, float nz) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(texture));
        var matrix = pose.last();
        consumer.addVertex(matrix, x0, y, z0).setColor(255, 255, 255, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, nx, ny, nz);
        consumer.addVertex(matrix, x0, y1, z1).setColor(255, 255, 255, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, nx, ny, nz);
        consumer.addVertex(matrix, x1, y1, z1).setColor(255, 255, 255, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, nx, ny, nz);
        consumer.addVertex(matrix, x1, y, z0).setColor(255, 255, 255, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, nx, ny, nz);
    }

    private static void wall(MultiBufferSource buffers, PoseStack pose, float x0, float y0, float z, float x1, float y1, float z1, int light) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(SIDE));
        var matrix = pose.last();
        consumer.addVertex(matrix, x0, y0, z).setColor(255, 255, 255, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 0, 1);
        consumer.addVertex(matrix, x1, y0, z1).setColor(255, 255, 255, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 0, 1);
        consumer.addVertex(matrix, x1, y1, z1).setColor(255, 255, 255, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 0, 1);
        consumer.addVertex(matrix, x0, y1, z).setColor(255, 255, 255, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 0, 1);
    }

    private static void wallX(MultiBufferSource buffers, PoseStack pose, float x, float y0, float z0, float y1, float z1, int light) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(SIDE));
        var matrix = pose.last();
        consumer.addVertex(matrix, x, y0, z0).setColor(255, 255, 255, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 1, 0, 0);
        consumer.addVertex(matrix, x, y0, z1).setColor(255, 255, 255, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 1, 0, 0);
        consumer.addVertex(matrix, x, y1, z1).setColor(255, 255, 255, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 1, 0, 0);
        consumer.addVertex(matrix, x, y1, z0).setColor(255, 255, 255, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 1, 0, 0);
    }

    private static void box(MultiBufferSource buffers, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
        faceColor(buffers, pose, x0, y1, z0, x1, y1, z1, color, light);
        faceColor(buffers, pose, x0, y0, z0, x1, y0, z1, color, light);
    }

    private static void faceColor(MultiBufferSource buffers, PoseStack pose, float x0, float y, float z0, float x1, float y1, float z1, int color, int light) {
        VertexConsumer consumer = buffers.getBuffer(RenderType.entitySolid(SIDE));
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        var matrix = pose.last();
        consumer.addVertex(matrix, x0, y, z0).setColor(r, g, b, 255).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x0, y1, z1).setColor(r, g, b, 255).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, 255).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
        consumer.addVertex(matrix, x1, y, z0).setColor(r, g, b, 255).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(matrix, 0, 1, 0);
    }

    private static void strip(MultiBufferSource buffers, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int color, int light) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        float px = len < 1.0E-4F ? 0.006F : -dz / len * 0.006F;
        float pz = len < 1.0E-4F ? 0.006F : dx / len * 0.006F;
        faceColor(buffers, pose, x0 - px, y0, z0 - pz, x1 + px, y1, z1 + pz, color, light);
    }
}
