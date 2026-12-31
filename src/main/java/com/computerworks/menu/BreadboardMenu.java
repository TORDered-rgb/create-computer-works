package com.computerworks.menu;

import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.registry.ModBlocks;
import com.computerworks.registry.ModMenus;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class BreadboardMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerLevelAccess access;

    public BreadboardMenu(int containerId, Inventory playerInventory, BreadboardBlockEntity board) {
        this(containerId, playerInventory, board.getBlockPos());
    }

    public BreadboardMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInventory, buf.readBlockPos());
    }

    private BreadboardMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        super(ModMenus.BREADBOARD.get(), containerId);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public BreadboardBlockEntity board(Player player) {
        BlockEntity blockEntity = player.level().getBlockEntity(blockPos);
        return blockEntity instanceof BreadboardBlockEntity board ? board : null;
    }

    public BreadboardState state(Player player) {
        BreadboardBlockEntity board = board(player);
        return board == null ? new BreadboardState() : board.state();
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.BREADBOARD.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
