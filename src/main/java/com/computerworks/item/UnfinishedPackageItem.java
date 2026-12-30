package com.computerworks.item;

import java.util.List;

import com.computerworks.component.CompiledChipComponent;
import com.computerworks.component.PackageComponent;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class UnfinishedPackageItem extends Item {
    public UnfinishedPackageItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CompiledChipComponent chip = stack.get(ModDataComponents.COMPILED_CHIP.get());
        PackageComponent progress = stack.get(ModDataComponents.PACKAGE.get());
        if (chip == null || progress == null) {
            tooltip.add(Component.translatable("item.computerworks.unfinished_package.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        String name = chip.name().isEmpty()
                ? Component.translatable("screen.computerworks.untitled").getString()
                : chip.name();
        tooltip.add(Component.literal(name).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable(
                "tooltip.computerworks.package.progress",
                progress.pinsAttached(),
                progress.pinsRequired()
        ).withStyle(ChatFormatting.GRAY));
        if (progress.job().readyForLid()) {
            tooltip.add(Component.translatable("tooltip.computerworks.package.lid").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("tooltip.computerworks.package.pins").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
