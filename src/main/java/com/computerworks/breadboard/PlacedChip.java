package com.computerworks.breadboard;

import com.computerworks.blueprint.CompiledChip;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.world.item.ItemStack;

/** One compiled DIP chip seated on the breadboard. The stack is returned when the chip is removed. */
public final class PlacedChip {
    private final int anchorCol;
    private final ItemStack stack;

    public PlacedChip(int anchorCol, ItemStack stack) {
        this.anchorCol = anchorCol;
        this.stack = stack.copy();
        this.stack.setCount(1);
    }

    public int anchorCol() {
        return anchorCol;
    }

    public ItemStack stack() {
        return stack.copy();
    }

    public CompiledChipComponent data() {
        return stack.get(ModDataComponents.COMPILED_CHIP.get());
    }

    public int packagePins() {
        CompiledChipComponent data = data();
        return data == null ? 0 : data.chip().packagePins();
    }

    public String chipName() {
        CompiledChipComponent data = data();
        if (data == null) {
            return "";
        }
        return data.name().isEmpty() ? data.chip().name() : data.name();
    }

    public String pinName(int packagePin) {
        CompiledChipComponent data = data();
        if (data == null) {
            return "";
        }
        CompiledChip chip = data.chip();
        for (int slot = 0; slot < chip.pinCount(); slot++) {
            if (chip.packagePin(slot) == packagePin) {
                String name = chip.pinName(slot);
                return name == null ? "" : name;
            }
        }
        return "";
    }

    public int[] holes() {
        return BreadboardSpec.chipHoles(anchorCol, packagePins());
    }

    public boolean occupies(int hole) {
        int[] holes = holes();
        if (holes == null) {
            return false;
        }
        for (int occupied : holes) {
            if (occupied == hole) {
                return true;
            }
        }
        return false;
    }

    public int packagePinAt(int hole) {
        int[] holes = holes();
        if (holes == null) {
            return 0;
        }
        for (int i = 0; i < holes.length; i++) {
            if (holes[i] == hole) {
                return i + 1;
            }
        }
        return 0;
    }
}
