package com.computerworks.item;

import java.util.List;

import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.ChipSupply;
import com.computerworks.blueprint.CompiledChip;
import com.computerworks.blueprint.DipPackage;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class DipChipItem extends Item {
    public DipChipItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (Boolean.TRUE.equals(stack.get(ModDataComponents.BURNT.get()))) {
            tooltip.add(Component.translatable("tooltip.computerworks.dip_chip.burnt").withStyle(ChatFormatting.RED));
        }
        CompiledChipComponent data = stack.get(ModDataComponents.COMPILED_CHIP.get());
        if (data == null) {
            tooltip.add(Component.translatable("item.computerworks.dip_chip.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        CompiledChip chip = data.chip();
        String name = data.name().isEmpty()
                ? Component.translatable("screen.computerworks.untitled").getString()
                : data.name();
        tooltip.add(Component.literal(name).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.computerworks.dip_chip.package", chip.packagePins()).withStyle(ChatFormatting.GRAY));
        try {
            int die = ChipLayout.fromBytes(chip.topology()).size();
            tooltip.add(Component.translatable("tooltip.computerworks.die", die, die).withStyle(ChatFormatting.GRAY));
        } catch (RuntimeException ignored) {
            // Older chips still show the package even if the stored layout cannot be read.
        }
        tooltip.add(Component.translatable(
                "tooltip.computerworks.dip_chip.supply",
                ChipSupply.NOMINAL_VOLTS,
                ChipSupply.MIN_VOLTS,
                ChipSupply.MAX_VOLTS
        ).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(
                chip.sequential() ? "tooltip.computerworks.dip_chip.sequential" : "tooltip.computerworks.dip_chip.combinational"
        ).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.computerworks.dip_chip.mount").withStyle(ChatFormatting.DARK_GRAY));
    }
}
