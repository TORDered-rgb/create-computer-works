package com.computerworks.client;

import com.computerworks.blueprint.BlueprintMarks;
import com.computerworks.component.ChipBlueprintComponent;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

/** Bright mark on an uncompiled blueprint that already holds a design. */
public final class BlueprintDecorator implements IItemDecorator {
    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        ChipBlueprintComponent data = stack.get(ModDataComponents.BLUEPRINT.get());
        if (!BlueprintMarks.uncompiledDesign(data, stack.has(ModDataComponents.COMPILED_CHIP.get()))) {
            return false;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        graphics.fill(x + 9, y - 1, x + 17, y + 9, 0xFF1A0A00);
        graphics.fill(x + 10, y, x + 16, y + 8, 0xFFFFE14A);
        graphics.drawString(font, "!", x + 11, y, 0xFFB00000, false);
        graphics.pose().popPose();
        return true;
    }
}
