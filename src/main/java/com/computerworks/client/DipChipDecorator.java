package com.computerworks.client;

import com.computerworks.blueprint.CompiledChip;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.IItemDecorator;

/** Lid markings on a compiled DIP chip in inventories, hotbars, and the drafting-table slot. */
public final class DipChipDecorator implements IItemDecorator {
    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        CompiledChipComponent data = stack.get(ModDataComponents.COMPILED_CHIP.get());
        if (data == null) {
            return false;
        }
        CompiledChip chip = data.chip();
        if (chip.markings().isEmpty()) {
            return false;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 200.0F);
        // Lid sits inside the pin rows. The top notch stays clear.
        LidPainter.draw(graphics, font, chip.markings(), x + 4, y + 3, x + 12, y + 14, FMLPaths.CONFIGDIR.get());
        graphics.fill(x + 6, y + 2, x + 10, y + 4, 0xFF1A1A1A);
        graphics.pose().popPose();
        return true;
    }
}
