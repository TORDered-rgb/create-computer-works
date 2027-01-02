package com.computerworks.registry;

import com.computerworks.ComputerWorks;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ComputerWorks.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.computerworks"))
            .icon(() -> new ItemStack(ModItems.IC_DRAFTING_TABLE.get()))
            .displayItems((parameters, output) -> {
                output.accept(ModItems.IC_DRAFTING_TABLE.get());
                if (com.computerworks.ComputerWorksFeatures.BREADBOARDS) {
                    output.accept(ModItems.BREADBOARD.get());
                }
                output.accept(ModItems.DIP_SWITCH_4.get());
                output.accept(ModItems.DIP_SWITCH_8.get());
                output.accept(ModItems.SLIDE_SWITCH.get());
                output.accept(ModItems.CHIP_BLUEPRINT.get());
                output.accept(ModItems.SILICON_DUST.get());
                output.accept(ModItems.TECHNICAL_SILICON.get());
                output.accept(ModItems.SEMI_REFINED_SILICON.get());
                output.accept(ModItems.REFINED_SILICON.get());
                output.accept(ModItems.TRIMMED_SILICON_INGOT.get());
                output.accept(ModItems.SILICON_SLAG.get());
                output.accept(ModItems.RAW_SILICON_WAFER.get());
                output.accept(ModItems.POLISHED_SILICON_WAFER.get());
                output.accept(ModItems.BARE_DIE.get());
                output.accept(ModItems.CHIP_BASE.get());
                output.accept(ModItems.PACKAGE_PIN.get());
                output.accept(ModItems.CHIP_LID.get());
                output.accept(ModItems.UNFINISHED_PACKAGE.get());
                output.accept(ModItems.DIP_CHIP.get());
            })
            .build());

    private ModCreativeTabs() {
    }
}
