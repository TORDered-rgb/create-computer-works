package com.computerworks.menu;

import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.breadboard.BreadboardState;
import com.computerworks.client.BreadboardLayout;
import com.computerworks.registry.ModBlocks;
import com.computerworks.registry.ModMenus;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class BreadboardMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final int boardIndex;
    private final ContainerLevelAccess access;
    private final int invLeft;
    private final int invTop;

    public BreadboardMenu(int containerId, Inventory playerInventory, BreadboardBlockEntity board, int boardIndex) {
        this(containerId, playerInventory, board.getBlockPos(), boardIndex, BreadboardLayout.preferred());
    }

    public BreadboardMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInventory, buf.readBlockPos(), buf.readVarInt(), BreadboardLayout.preferred());
    }

    private BreadboardMenu(int containerId, Inventory playerInventory, BlockPos pos, int boardIndex, BreadboardLayout.Metrics metrics) {
        super(ModMenus.BREADBOARD.get(), containerId);
        this.blockPos = pos;
        this.boardIndex = boardIndex;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.invLeft = metrics.invLeft();
        this.invTop = metrics.invTop();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, invLeft + col * 18, invTop + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, invLeft + col * 18, invTop + 58));
        }
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public int boardIndex() {
        return boardIndex;
    }

    public int invLeft() {
        return invLeft;
    }

    public int invTop() {
        return invTop;
    }

    public BreadboardBlockEntity board(Player player) {
        BlockEntity blockEntity = player.level().getBlockEntity(blockPos);
        return blockEntity instanceof BreadboardBlockEntity board ? board : null;
    }

    public BreadboardState state(Player player) {
        BreadboardBlockEntity board = board(player);
        return board == null ? new BreadboardState() : board.state(boardIndex);
    }

    @Override
    public boolean stillValid(Player player) {
        if (!stillValid(access, player, ModBlocks.BREADBOARD.get())) {
            return false;
        }
        BreadboardBlockEntity board = board(player);
        return board != null && board.board(boardIndex) != null;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return result;
        }
        ItemStack stack = slot.getItem();
        result = stack.copy();
        if (index < 27) {
            if (!moveItemStackTo(stack, 27, 36, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 27, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return result;
    }
}
