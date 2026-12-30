package com.computerworks.menu;

import com.computerworks.blockentity.IcDraftingTableBlockEntity;
import com.computerworks.blueprint.ChipCompiler;
import com.computerworks.blueprint.ChipLayout;
import com.computerworks.component.ChipBlueprintComponent;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModBlocks;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;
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
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class IcDraftingTableMenu extends AbstractContainerMenu {
    public static final int IMAGE_WIDTH = 390;
    // 356 fits a 1080p window at GUI scale 3 (360 logical pixels) with the title still on screen.
    public static final int IMAGE_HEIGHT = 356;
    public static final int CANVAS_X = 8;
    public static final int CANVAS_Y = 16;
    public static final int CELL = 7;
    /** Viewport in pixels. The die is fitted into this square and can be zoomed. */
    public static final int CANVAS = CELL * ChipLayout.SIZE;
    public static final int SLOT_X = 248;
    public static final int SLOT_Y = 236;
    /** Right of the DIP button, on the same row. Width fits «Скомпилировать». */
    public static final int COMPILE_X = 246 + 42;
    public static final int COMPILE_Y = 196;
    public static final int COMPILE_WIDTH = 94;
    public static final int INV_LEFT = (IMAGE_WIDTH - 162) / 2;
    public static final int INV_TOP = 276;

    private final BlockPos blockPos;
    private final ContainerLevelAccess access;
    private final IItemHandler blueprintHandler;

    public IcDraftingTableMenu(int containerId, Inventory playerInventory, IcDraftingTableBlockEntity table) {
        this(containerId, playerInventory, table.getBlockPos(), table.getInventory());
    }

    public IcDraftingTableMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInventory, buf.readBlockPos());
    }

    private IcDraftingTableMenu(int containerId, Inventory playerInventory, BlockPos pos) {
        this(containerId, playerInventory, pos, handlerAt(playerInventory, pos));
    }

    private IcDraftingTableMenu(int containerId, Inventory playerInventory, BlockPos pos, IItemHandler handler) {
        super(ModMenus.IC_DRAFTING_TABLE.get(), containerId);
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);
        this.blueprintHandler = handler;
        addSlot(new BlueprintSlot(handler, 0, SLOT_X, SLOT_Y));

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, INV_LEFT + col * 18, INV_TOP + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, INV_LEFT + col * 18, INV_TOP + 58));
        }
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public ItemStack blueprintStack() {
        ItemStack slotted = getSlot(0).getItem();
        if (!slotted.isEmpty()) {
            return slotted;
        }
        return blueprintHandler.getStackInSlot(0);
    }

    public void applyBlueprint(String name, ChipLayout layout) {
        ItemStack stack = blueprintHandler.getStackInSlot(0);
        if (!stack.is(ModItems.CHIP_BLUEPRINT.get())) {
            return;
        }
        ItemStack updated = stack.copy();
        updated.set(ModDataComponents.BLUEPRINT.get(), new ChipBlueprintComponent(name, layout));
        updated.remove(ModDataComponents.COMPILED_CHIP.get());
        if (blueprintHandler instanceof ItemStackHandler itemHandler) {
            itemHandler.setStackInSlot(0, updated);
            broadcastChanges();
        }
    }

    public record CompileOutcome(boolean ok, String messageKey, int packagePins) {
    }

    /** Stamp the blueprint in the table. A failed compile clears any previous stamp. */
    public CompileOutcome compileBlueprint() {
        ItemStack stack = blueprintHandler.getStackInSlot(0);
        if (!stack.is(ModItems.CHIP_BLUEPRINT.get())) {
            return new CompileOutcome(false, "message.computerworks.no_blueprint", 0);
        }
        ChipBlueprintComponent data = stack.get(ModDataComponents.BLUEPRINT.get());
        if (data == null) {
            return new CompileOutcome(false, "message.computerworks.compile_invalid", 0);
        }
        ChipCompiler.Result result = ChipCompiler.compile(data.name(), data.layout());
        ItemStack updated = stack.copy();
        if (!result.ok()) {
            updated.remove(ModDataComponents.COMPILED_CHIP.get());
            storeBlueprint(updated);
            return new CompileOutcome(false, result.errorKey(), 0);
        }
        updated.set(ModDataComponents.COMPILED_CHIP.get(), new CompiledChipComponent(data.name(), result.chip()));
        storeBlueprint(updated);
        return new CompileOutcome(true, "message.computerworks.compile_table_ok", result.chip().packagePins());
    }

    private void storeBlueprint(ItemStack updated) {
        if (blueprintHandler instanceof ItemStackHandler itemHandler) {
            itemHandler.setStackInSlot(0, updated);
            broadcastChanges();
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.IC_DRAFTING_TABLE.get());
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
        if (index == 0) {
            if (!moveItemStackTo(stack, 1, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.is(ModItems.CHIP_BLUEPRINT.get())) {
            if (!moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index < 28) {
            if (!moveItemStackTo(stack, 28, 37, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 1, 28, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return result;
    }

    private static IItemHandler handlerAt(Inventory playerInventory, BlockPos pos) {
        BlockEntity blockEntity = playerInventory.player.level().getBlockEntity(pos);
        if (blockEntity instanceof IcDraftingTableBlockEntity table) {
            return table.getInventory();
        }
        return new ItemStackHandler(1);
    }

    private static final class BlueprintSlot extends SlotItemHandler {
        private BlueprintSlot(IItemHandler handler, int index, int x, int y) {
            super(handler, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return stack.is(ModItems.CHIP_BLUEPRINT.get());
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
