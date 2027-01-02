package com.computerworks.item;

import java.util.List;

import com.computerworks.blueprint.ChipCompiler;
import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.ChipNetlist;
import com.computerworks.blueprint.ChipNetlistAnalyzer;
import com.computerworks.blueprint.DieArea;
import com.computerworks.component.ChipBlueprintComponent;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class ChipBlueprintItem extends Item {
    public ChipBlueprintItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            compile(player, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        InteractionResultHolder<ItemStack> result = use(context.getLevel(), player, context.getHand());
        return result.getResult();
    }

    private static void compile(Player player, ItemStack stack) {
        ChipBlueprintComponent data = stack.get(ModDataComponents.BLUEPRINT.get());
        if (data == null) {
            player.displayClientMessage(Component.translatable("message.computerworks.compile_invalid"), true);
            return;
        }
        ChipLayout layout = data.layout();
        layout.setMarkings(com.computerworks.blueprint.LidImages.embed(
                layout.markings(),
                net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get()
        ));
        ChipCompiler.Result result = ChipCompiler.compile(data.name(), layout);
        if (!result.ok()) {
            stack.remove(ModDataComponents.COMPILED_CHIP.get());
            player.displayClientMessage(Component.translatable(result.errorKey()), true);
            return;
        }
        stack.set(ModDataComponents.COMPILED_CHIP.get(), new CompiledChipComponent(data.name(), result.chip()));
        if (player.getAbilities().instabuild) {
            ItemStack chip = new ItemStack(ModItems.dipChip(result.chip().packagePins()));
            chip.set(ModDataComponents.COMPILED_CHIP.get(), new CompiledChipComponent(data.name(), result.chip()));
            if (!player.getInventory().add(chip)) {
                player.drop(chip, false);
            }
            player.displayClientMessage(Component.translatable("message.computerworks.compile_ok", result.chip().packagePins()), true);
            return;
        }
        player.displayClientMessage(Component.translatable("message.computerworks.compile_ready"), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ChipBlueprintComponent data = stack.get(ModDataComponents.BLUEPRINT.get());
        if (data == null) {
            tooltip.add(Component.translatable("item.computerworks.chip_blueprint.empty").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("item.computerworks.chip_blueprint.hint").withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.translatable("item.computerworks.chip_blueprint.compile").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        String name = data.name().isEmpty()
                ? Component.translatable("screen.computerworks.untitled").getString()
                : data.name();
        tooltip.add(Component.literal(name).withStyle(ChatFormatting.AQUA));
        ChipLayout layout = data.layout();
        ChipNetlist netlist = ChipNetlistAnalyzer.analyze(layout);
        tooltip.add(Component.translatable("tooltip.computerworks.die", layout.size(), layout.size()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(
                "tooltip.computerworks.die_area",
                DieArea.formatMm2(DieArea.hundredths(layout.size()))
        ).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(
                "tooltip.computerworks.stats",
                netlist.nmosCount(),
                netlist.pmosCount(),
                netlist.pinCount()
        ).withStyle(ChatFormatting.GRAY));
        if (netlist.warnings().isEmpty()) {
            tooltip.add(Component.translatable("tooltip.computerworks.clean").withStyle(ChatFormatting.DARK_GREEN));
        } else {
            tooltip.add(Component.translatable("tooltip.computerworks.warnings", netlist.warnings().size()).withStyle(ChatFormatting.GOLD));
        }
        if (stack.has(ModDataComponents.COMPILED_CHIP.get())) {
            tooltip.add(Component.translatable("item.computerworks.chip_blueprint.ready").withStyle(ChatFormatting.GREEN));
        } else if (layout.hasDesign()) {
            tooltip.add(Component.translatable("item.computerworks.chip_blueprint.uncompiled").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("item.computerworks.chip_blueprint.compile").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable("item.computerworks.chip_blueprint.compile").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
