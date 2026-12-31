package com.computerworks.blockentity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import com.computerworks.breadboard.BreadboardState;
import com.computerworks.menu.BreadboardMenu;
import com.computerworks.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BreadboardBlockEntity extends BlockEntity implements MenuProvider {
    private final BreadboardState state = new BreadboardState();
    private final Deque<BreadboardState> undo = new ArrayDeque<>();
    private final Deque<BreadboardState> redo = new ArrayDeque<>();

    public BreadboardBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.BREADBOARD.get(), pos, blockState);
    }

    public BreadboardState state() {
        return state;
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
        restore(undo.pop());
        return true;
    }

    public boolean redo() {
        if (redo.isEmpty()) {
            return false;
        }
        undo.push(state.copy());
        restore(redo.pop());
        return true;
    }

    private void restore(BreadboardState snapshot) {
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

    public void dropContents() {
        if (level == null || level.isClientSide) {
            return;
        }
        List<ItemStack> chips = state.takeAllChips();
        SimpleContainer container = new SimpleContainer(chips.size());
        for (int i = 0; i < chips.size(); i++) {
            container.setItem(i, chips.get(i));
        }
        Containers.dropContents(level, worldPosition, container);
        markUpdated();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Board", state.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Board")) {
            state.load(tag.getCompound("Board"), registries);
        }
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
