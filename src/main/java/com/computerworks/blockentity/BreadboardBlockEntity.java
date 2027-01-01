package com.computerworks.blockentity;

import java.util.ArrayDeque;
import java.util.Deque;

import com.computerworks.block.BreadboardBlock;
import com.computerworks.breadboard.BreadboardMount;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.component.BreadboardContents;
import com.computerworks.menu.BreadboardMenu;
import com.computerworks.registry.ModBlockEntities;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BreadboardBlockEntity extends BlockEntity implements MenuProvider {
    private final BreadboardState state = new BreadboardState();
    private final Deque<BreadboardState> undo = new ArrayDeque<>();
    private final Deque<BreadboardState> redo = new ArrayDeque<>();
    private int offsetU;
    private int offsetV;
    private boolean dropped;

    public BreadboardBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.BREADBOARD.get(), pos, blockState);
    }

    public BreadboardState state() {
        return state;
    }

    public int offsetU() {
        return offsetU;
    }

    public int offsetV() {
        return offsetV;
    }

    public void setMount(int offsetU, int offsetV) {
        this.offsetU = offsetU;
        this.offsetV = offsetV;
        markUpdated();
    }

    public void restore(BreadboardContents contents) {
        state.loadContents(contents);
        markUpdated();
    }

    public void pushUndo() {
        pushUndoFrom(state.copy());
    }

    public void pushUndoFrom(BreadboardState snapshot) {
        undo.push(snapshot);
        while (undo.size() > 64) {
            undo.removeLast();
        }
        redo.clear();
    }

    public boolean undo() {
        if (undo.isEmpty()) {
            return false;
        }
        redo.push(state.copy());
        restoreSnapshot(undo.pop());
        return true;
    }

    public boolean redo() {
        if (redo.isEmpty()) {
            return false;
        }
        undo.push(state.copy());
        restoreSnapshot(redo.pop());
        return true;
    }

    private void restoreSnapshot(BreadboardState snapshot) {
        CompoundTag tag = snapshot.save(level.registryAccess());
        state.load(tag, level.registryAccess());
        markUpdated();
    }

    public void markUpdated() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public void dropAsItem() {
        if (dropped || level == null || level.isClientSide) {
            return;
        }
        dropped = true;
        ItemStack stack = new ItemStack(ModItems.BREADBOARD.get());
        BreadboardContents contents = BreadboardContents.from(state);
        if (!contents.isEmpty()) {
            stack.set(ModDataComponents.BREADBOARD_CONTENTS.get(), contents);
        }
        state.takeAllChips();
        Block.popResource(level, worldPosition, stack);
    }

    public VoxelShape shape(BlockState state) {
        return shapeFor(state, offsetU, offsetV);
    }

    public static VoxelShape defaultShape(BlockState state) {
        return shapeFor(state, 5, 7);
    }

    private static VoxelShape shapeFor(BlockState state, int u, int v) {
        Direction attach = state.getValue(BreadboardBlock.ATTACH);
        Direction facing = state.getValue(BreadboardBlock.FACING);
        boolean alongFacing = facing.getAxis() == Direction.Axis.Z;
        // Map face U/V into block XYZ. Thickness is 0.5 px.
        double thickness = 0.5;
        return switch (attach) {
            case UP -> boxOnFloor(u, v, facing, thickness);
            case DOWN -> boxOnCeiling(u, v, facing, thickness);
            default -> boxOnWall(attach, u, v, facing, thickness);
        };
    }

    private static VoxelShape boxOnFloor(int u, int v, Direction facing, double thickness) {
        boolean lengthZ = facing.getAxis() == Direction.Axis.Z;
        int sizeX = lengthZ ? BreadboardMount.WIDTH : BreadboardMount.LENGTH;
        int sizeZ = lengthZ ? BreadboardMount.LENGTH : BreadboardMount.WIDTH;
        return Block.box(u, 0, v, u + sizeX, thickness, v + sizeZ);
    }

    private static VoxelShape boxOnCeiling(int u, int v, Direction facing, double thickness) {
        boolean lengthZ = facing.getAxis() == Direction.Axis.Z;
        int sizeX = lengthZ ? BreadboardMount.WIDTH : BreadboardMount.LENGTH;
        int sizeZ = lengthZ ? BreadboardMount.LENGTH : BreadboardMount.WIDTH;
        return Block.box(u, 16 - thickness, v, u + sizeX, 16, v + sizeZ);
    }

    private static VoxelShape boxOnWall(Direction attach, int u, int v, Direction facing, double thickness) {
        // u runs horizontally across the wall, v runs vertically.
        boolean lengthHorizontal = facing.getAxis() != attach.getAxis() && facing.getAxis() != Direction.Axis.Y;
        int sizeU = lengthHorizontal ? BreadboardMount.LENGTH : BreadboardMount.WIDTH;
        int sizeV = lengthHorizontal ? BreadboardMount.WIDTH : BreadboardMount.LENGTH;
        double x0;
        double x1;
        double z0;
        double z1;
        if (attach.getAxis() == Direction.Axis.Z) {
            x0 = u;
            x1 = u + sizeU;
            z0 = attach == Direction.SOUTH ? 0 : 16 - thickness;
            z1 = attach == Direction.SOUTH ? thickness : 16;
        } else {
            z0 = u;
            z1 = u + sizeU;
            x0 = attach == Direction.EAST ? 0 : 16 - thickness;
            x1 = attach == Direction.EAST ? thickness : 16;
        }
        return Block.box(x0, v, z0, x1, v + sizeV, z1);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Board", state.save(registries));
        tag.putInt("OffU", offsetU);
        tag.putInt("OffV", offsetV);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Board")) {
            state.load(tag.getCompound("Board"), registries);
        }
        offsetU = tag.getInt("OffU");
        offsetV = tag.getInt("OffV");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.computerworks.breadboard");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new BreadboardMenu(containerId, inventory, this);
    }
}
