package com.computerworks.item;

import java.util.List;

import com.computerworks.block.BreadboardBlock;
import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardMount;
import com.computerworks.component.BreadboardContents;
import com.computerworks.registry.ModBlocks;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.Vec3;

public class BreadboardItem extends BlockItem {
    public BreadboardItem(Properties properties) {
        super(ModBlocks.BREADBOARD.get(), properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        if (!result.consumesAction() || context.getLevel().isClientSide) {
            return result;
        }
        BlockPos pos = context.getClickedPos();
        if (context.getLevel().getBlockEntity(pos) instanceof BreadboardBlockEntity board) {
            mountNew(board, context.getClickedFace(), context.getHorizontalDirection(), context.getClickLocation(), pos, context.getItemInHand());
        }
        return result;
    }

    public InteractionResult placeOnBoard(net.minecraft.world.entity.player.Player player, net.minecraft.world.level.Level level, BlockPos pos, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BreadboardBlockEntity board)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = player.getItemInHand(hand);
        Direction face = hit.getDirection();
        Direction facing = player.getDirection();
        if (!addMounted(board, face, facing, hit.getLocation(), pos, stack)) {
            return InteractionResult.FAIL;
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    private static void mountNew(BreadboardBlockEntity board, Direction face, Direction facing, Vec3 hit, BlockPos pos, ItemStack stack) {
        double[] uv = faceUv(face, hit, pos);
        boolean alongU = BreadboardMount.alongU(face, facing);
        BreadboardMount.Offset offset = BreadboardMount.snap(uv[0], uv[1], alongU);
        board.setMount(offset.u(), offset.v());
        BreadboardContents contents = stack.get(ModDataComponents.BREADBOARD_CONTENTS.get());
        if (contents != null) {
            board.restore(contents);
        }
    }

    private static boolean addMounted(BreadboardBlockEntity board, Direction face, Direction facing, Vec3 hit, BlockPos pos, ItemStack stack) {
        double[] uv = faceUv(face, hit, pos);
        boolean alongU = BreadboardMount.alongU(face, facing);
        BreadboardMount.Offset offset = BreadboardMount.snap(uv[0], uv[1], alongU);
        return board.addBoard(face, facing, offset.u(), offset.v(), stack.get(ModDataComponents.BREADBOARD_CONTENTS.get()));
    }

    private static double[] faceUv(Direction face, Vec3 hit, BlockPos pos) {
        double x = (hit.x - pos.getX()) * 16.0;
        double y = (hit.y - pos.getY()) * 16.0;
        double z = (hit.z - pos.getZ()) * 16.0;
        return switch (face) {
            case UP, DOWN -> new double[] {x, z};
            case NORTH, SOUTH -> new double[] {x, y};
            default -> new double[] {z, y};
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BreadboardContents contents = stack.get(ModDataComponents.BREADBOARD_CONTENTS.get());
        if (contents == null || contents.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.computerworks.breadboard.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable(
                "tooltip.computerworks.breadboard.contents",
                contents.chips().size(),
                contents.jumpers().size()
        ).withStyle(ChatFormatting.GRAY));
    }
}
