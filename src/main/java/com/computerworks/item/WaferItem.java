package com.computerworks.item;

import java.util.List;

import com.computerworks.blueprint.DieArea;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.component.WaferComponent;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class WaferItem extends Item {
    public WaferItem(Properties properties) {
        super(properties);
    }

    public static WaferComponent data(ItemStack stack) {
        WaferComponent data = stack.get(ModDataComponents.WAFER.get());
        return data == null ? WaferComponent.fresh() : data;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        WaferComponent wafer = data(stack);
        tooltip.add(Component.translatable(
                "tooltip.computerworks.wafer.area",
                DieArea.formatMm2(wafer.remainingHundredths())
        ).withStyle(ChatFormatting.GRAY));
        if (wafer.exposed()) {
            tooltip.add(Component.translatable("tooltip.computerworks.wafer.exposed", wafer.exposedSize(), wafer.exposedSize())
                    .withStyle(ChatFormatting.GOLD));
            CompiledChipComponent chip = stack.get(ModDataComponents.COMPILED_CHIP.get());
            if (chip != null && !chip.name().isEmpty()) {
                tooltip.add(Component.literal(chip.name()).withStyle(ChatFormatting.AQUA));
            }
        } else if (wafer.remainingHundredths() <= 0) {
            tooltip.add(Component.translatable("tooltip.computerworks.wafer.exhausted").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.computerworks.wafer.blank").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
