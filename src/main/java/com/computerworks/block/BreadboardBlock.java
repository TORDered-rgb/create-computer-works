package com.computerworks.block;

import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.component.BreadboardContents;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BreadboardBlock extends BaseEntityBlock {
    public static final MapCodec<BreadboardBlock> CODEC = simpleCodec(BreadboardBlock::new);
    public static final DirectionProperty ATTACH = DirectionProperty.create("attach");
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BreadboardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ATTACH, Direction.UP).setValue(FACING, Direction.NORTH));
    }

    @Override
    public MapCodec<BreadboardBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ATTACH, FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction facing = context.getHorizontalDirection();
        BlockState state = defaultBlockState().setValue(ATTACH, face).setValue(FACING, facing);
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ATTACH, rotation.rotate(state.getValue(ATTACH))).setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(ATTACH)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof BreadboardBlockEntity board) {
            return board.shape(state);
        }
        return BreadboardBlockEntity.defaultShape(state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BreadboardBlockEntity(pos, state);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hitResult) {
        if (stack.getItem() instanceof com.computerworks.item.BreadboardItem item) {
            InteractionResult result = item.placeOnBoard(player, level, pos, hand, hitResult);
            return result.consumesAction() ? net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide) : net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof BreadboardBlockEntity board) {
            int index = board.boardAt(
                    hitResult.getLocation().x - pos.getX(),
                    hitResult.getLocation().y - pos.getY(),
                    hitResult.getLocation().z - pos.getZ()
            );
            if (index < 0) {
                index = 0;
            }
            board.setOpenBoard(index);
            int opened = index;
            serverPlayer.openMenu(board, buf -> {
                buf.writeBlockPos(pos);
                buf.writeVarInt(opened);
            });
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(ModItems.BREADBOARD.get());
        if (level.getBlockEntity(pos) instanceof BreadboardBlockEntity board && board.boardCount() > 0) {
            BreadboardContents contents = BreadboardContents.from(board.state(0));
            if (!contents.isEmpty()) {
                stack.set(ModDataComponents.BREADBOARD_CONTENTS.get(), contents);
            }
        }
        return stack;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof BreadboardBlockEntity board && board.boardCount() > 0) {
            for (BreadboardBlockEntity.MountedBoard mounted : board.boards()) {
                BlockPos support = pos.relative(mounted.attach.getOpposite());
                if (!level.getBlockState(support).isFaceSturdy(level, support, mounted.attach)) {
                    return false;
                }
            }
            return true;
        }
        Direction attach = state.getValue(ATTACH);
        BlockPos support = pos.relative(attach.getOpposite());
        return level.getBlockState(support).isFaceSturdy(level, support, attach);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (level.getBlockEntity(pos) instanceof BreadboardBlockEntity board && board.boardCount() > 0) {
            Direction attach = direction.getOpposite();
            boolean supported = true;
            for (BreadboardBlockEntity.MountedBoard mounted : board.boards()) {
                if (mounted.attach == attach) {
                    BlockPos support = pos.relative(mounted.attach.getOpposite());
                    supported &= level.getBlockState(support).isFaceSturdy(level, support, mounted.attach);
                }
            }
            if (!supported && level instanceof Level real && !real.isClientSide) {
                board.dropUnsupported(attach);
                if (board.boardCount() == 0) {
                    return Blocks.AIR.defaultBlockState();
                }
            }
            return state;
        }
        return !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, com.computerworks.registry.ModBlockEntities.BREADBOARD.get(), BreadboardBlockEntity::serverTick);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BreadboardBlockEntity board) {
            board.dropAsItem();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
