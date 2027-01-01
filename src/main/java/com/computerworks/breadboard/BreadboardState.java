package com.computerworks.breadboard;

import java.util.ArrayList;
import java.util.List;

import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * Saved breadboard contents. The netlist is derived from strips, jumpers, and chip pin seats
 * so a later in-mod simulation can run without changing this storage.
 */
public final class BreadboardState {
    private final List<PlacedChip> chips = new ArrayList<>();
    private final List<BreadboardJumper> jumpers = new ArrayList<>();

    public List<PlacedChip> chips() {
        return List.copyOf(chips);
    }

    public List<BreadboardJumper> jumpers() {
        return List.copyOf(jumpers);
    }

    public BreadboardState copy() {
        BreadboardState copy = new BreadboardState();
        for (PlacedChip chip : chips) {
            copy.chips.add(new PlacedChip(chip.anchorCol(), chip.stack()));
        }
        copy.jumpers.addAll(jumpers);
        return copy;
    }

    public PlacedChip chipAt(int hole) {
        for (PlacedChip chip : chips) {
            if (chip.occupies(hole)) {
                return chip;
            }
        }
        return null;
    }

    public boolean occupied(int hole) {
        return chipAt(hole) != null;
    }

    public String placeFailure(int anchorCol, ItemStack stack) {
        if (stack.isEmpty() || !isDip(stack)) {
            return "message.computerworks.breadboard_need_chip";
        }
        CompiledChipComponent data = stack.get(ModDataComponents.COMPILED_CHIP.get());
        if (data == null) {
            return "message.computerworks.breadboard_need_compiled";
        }
        int[] holes = BreadboardSpec.chipHoles(anchorCol, data.chip().packagePins());
        if (holes == null) {
            return "message.computerworks.breadboard_no_fit";
        }
        for (int hole : holes) {
            if (occupied(hole)) {
                return "message.computerworks.breadboard_overlap";
            }
        }
        return null;
    }

    public boolean placeChip(int anchorCol, ItemStack stack) {
        if (placeFailure(anchorCol, stack) != null) {
            return false;
        }
        chips.add(new PlacedChip(anchorCol, stack));
        return true;
    }

    public ItemStack removeChipAt(int hole) {
        for (int i = 0; i < chips.size(); i++) {
            if (chips.get(i).occupies(hole)) {
                return chips.remove(i).stack();
            }
        }
        return ItemStack.EMPTY;
    }

    public boolean addJumper(int from, int to, int color) {
        if (!BreadboardSpec.validHole(from) || !BreadboardSpec.validHole(to) || from == to) {
            return false;
        }
        for (BreadboardJumper jumper : jumpers) {
            if ((jumper.from() == from && jumper.to() == to) || (jumper.from() == to && jumper.to() == from)) {
                return false;
            }
        }
        jumpers.add(new BreadboardJumper(from, to, color));
        return true;
    }

    public boolean removeJumperAt(int hole) {
        for (int i = jumpers.size() - 1; i >= 0; i--) {
            if (jumpers.get(i).touches(hole)) {
                jumpers.remove(i);
                return true;
            }
        }
        return false;
    }

    public List<ItemStack> takeAllChips() {
        List<ItemStack> stacks = new ArrayList<>();
        for (PlacedChip chip : chips) {
            stacks.add(chip.stack());
        }
        chips.clear();
        jumpers.clear();
        return stacks;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ListTag chipTags = new ListTag();
        for (PlacedChip chip : chips) {
            CompoundTag chipTag = new CompoundTag();
            chipTag.putInt("Col", chip.anchorCol());
            chipTag.put("Item", chip.stack().save(registries, new CompoundTag()));
            chipTags.add(chipTag);
        }
        tag.put("Chips", chipTags);
        ListTag jumperTags = new ListTag();
        for (BreadboardJumper jumper : jumpers) {
            CompoundTag jumperTag = new CompoundTag();
            jumperTag.putInt("From", jumper.from());
            jumperTag.putInt("To", jumper.to());
            jumperTag.putInt("Color", jumper.color());
            jumperTags.add(jumperTag);
        }
        tag.put("Jumpers", jumperTags);
        return tag;
    }

    public void loadContents(com.computerworks.component.BreadboardContents contents) {
        chips.clear();
        jumpers.clear();
        if (contents == null) {
            return;
        }
        for (com.computerworks.component.BreadboardContents.SeatedChip chip : contents.chips()) {
            if (!chip.stack().isEmpty()) {
                chips.add(new PlacedChip(chip.col(), chip.stack()));
            }
        }
        for (com.computerworks.component.BreadboardContents.SavedJumper jumper : contents.jumpers()) {
            try {
                jumpers.add(new BreadboardJumper(jumper.from(), jumper.to(), jumper.color()));
            } catch (IllegalArgumentException ignored) {
                // Skip a corrupt jumper and keep the rest of the board.
            }
        }
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        chips.clear();
        jumpers.clear();
        ListTag chipTags = tag.getList("Chips", Tag.TAG_COMPOUND);
        for (int i = 0; i < chipTags.size(); i++) {
            CompoundTag chipTag = chipTags.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(registries, chipTag.getCompound("Item"));
            if (!stack.isEmpty()) {
                chips.add(new PlacedChip(chipTag.getInt("Col"), stack));
            }
        }
        ListTag jumperTags = tag.getList("Jumpers", Tag.TAG_COMPOUND);
        for (int i = 0; i < jumperTags.size(); i++) {
            CompoundTag jumperTag = jumperTags.getCompound(i);
            try {
                jumpers.add(new BreadboardJumper(jumperTag.getInt("From"), jumperTag.getInt("To"), jumperTag.getInt("Color")));
            } catch (IllegalArgumentException ignored) {
                // Skip a corrupt jumper and keep the rest of the board.
            }
        }
    }

    public static boolean isDip(ItemStack stack) {
        if (stack.is(ModItems.DIP_CHIP.get())) {
            return true;
        }
        for (int pins = 2; pins <= 26; pins += 2) {
            if (stack.is(ModItems.dipChip(pins))) {
                return true;
            }
        }
        return false;
    }
}
