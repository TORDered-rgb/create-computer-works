package com.computerworks.item;

import java.util.List;

import com.computerworks.blueprint.ChipLayout;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class BareDieItem extends Item {
    public BareDieItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CompiledChipComponent data = stack.get(ModDataComponents.COMPILED_CHIP.get());
        if (data == null) {
            tooltip.add(Component.translatable("item.computerworks.bare_die.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        String name = data.name().isEmpty()
                ? Component.translatable("screen.computerworks.untitled").getString()
                : data.name();
        tooltip.add(Component.literal(name).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.computerworks.dip_chip.package", data.chip().packagePins())
                .withStyle(ChatFormatting.GRAY));
        try {
            int die = ChipLayout.fromBytes(data.chip().topology()).size();
            tooltip.add(Component.translatable("tooltip.computerworks.die", die, die).withStyle(ChatFormatting.GRAY));
        } catch (RuntimeException ignored) {
            // Older programs still package if the topology cannot be shown.
        }
        tooltip.add(Component.translatable("tooltip.computerworks.bare_die.pack").withStyle(ChatFormatting.DARK_GRAY));
    }
}
