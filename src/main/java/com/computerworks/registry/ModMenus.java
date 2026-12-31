package com.computerworks.registry;

import com.computerworks.ComputerWorks;
import com.computerworks.menu.BreadboardMenu;
import com.computerworks.menu.IcDraftingTableMenu;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ComputerWorks.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<IcDraftingTableMenu>> IC_DRAFTING_TABLE =
            MENUS.register("ic_drafting_table", () -> IMenuTypeExtension.create(IcDraftingTableMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<BreadboardMenu>> BREADBOARD =
            MENUS.register("breadboard", () -> IMenuTypeExtension.create(BreadboardMenu::new));

    private ModMenus() {
    }
}
