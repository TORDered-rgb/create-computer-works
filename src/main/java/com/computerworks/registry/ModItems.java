package com.computerworks.registry;

import java.util.HashMap;
import java.util.Map;

import com.computerworks.ComputerWorks;
import com.computerworks.item.BareDieItem;
import com.computerworks.item.ChipBlueprintItem;
import com.computerworks.item.DipChipItem;
import com.computerworks.item.TooltipItem;
import com.computerworks.item.UnfinishedPackageItem;
import com.computerworks.item.WaferItem;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ComputerWorks.MOD_ID);
    private static final Map<Integer, DeferredHolder<Item, DipChipItem>> DIP_CHIPS = new HashMap<>();

    public static final DeferredHolder<Item, BlockItem> IC_DRAFTING_TABLE = ITEMS.register(
            "ic_drafting_table",
            () -> new BlockItem(ModBlocks.IC_DRAFTING_TABLE.get(), new Item.Properties())
    );

    public static final DeferredHolder<Item, BlockItem> BREADBOARD = ITEMS.register(
            "breadboard",
            () -> new com.computerworks.item.BreadboardItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<Item, ChipBlueprintItem> CHIP_BLUEPRINT = ITEMS.register(
            "chip_blueprint",
            () -> new ChipBlueprintItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))
    );

    public static final DeferredHolder<Item, TooltipItem> SILICON_DUST = material("silicon_dust", "tooltip.computerworks.silicon_dust");
    public static final DeferredHolder<Item, TooltipItem> TECHNICAL_SILICON = material("technical_silicon", "tooltip.computerworks.technical_silicon");
    public static final DeferredHolder<Item, TooltipItem> SEMI_REFINED_SILICON = material("semi_refined_silicon", "tooltip.computerworks.semi_refined_silicon");
    public static final DeferredHolder<Item, TooltipItem> REFINED_SILICON = material("refined_silicon", "tooltip.computerworks.refined_silicon");
    public static final DeferredHolder<Item, TooltipItem> TRIMMED_SILICON_INGOT = material("trimmed_silicon_ingot", "tooltip.computerworks.trimmed_silicon_ingot");
    public static final DeferredHolder<Item, TooltipItem> SILICON_SLAG = material("silicon_slag", "tooltip.computerworks.silicon_slag");
    public static final DeferredHolder<Item, TooltipItem> RAW_SILICON_WAFER = material("raw_silicon_wafer", "tooltip.computerworks.raw_silicon_wafer");
    public static final DeferredHolder<Item, WaferItem> POLISHED_SILICON_WAFER = ITEMS.register(
            "polished_silicon_wafer",
            () -> new WaferItem(new Item.Properties().stacksTo(16))
    );
    public static final DeferredHolder<Item, BareDieItem> BARE_DIE = ITEMS.register(
            "bare_die",
            () -> new BareDieItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON))
    );
    public static final DeferredHolder<Item, TooltipItem> CHIP_BASE = material("chip_base", "tooltip.computerworks.chip_base");
    public static final DeferredHolder<Item, TooltipItem> CHIP_LID = material("chip_lid", "tooltip.computerworks.chip_lid");
    public static final DeferredHolder<Item, TooltipItem> PACKAGE_PIN = ITEMS.register(
            "package_pin",
            () -> new TooltipItem(new Item.Properties().stacksTo(64), "tooltip.computerworks.package_pin")
    );
    public static final DeferredHolder<Item, UnfinishedPackageItem> UNFINISHED_PACKAGE = ITEMS.register(
            "unfinished_package",
            () -> new UnfinishedPackageItem(new Item.Properties().stacksTo(16))
    );

    public static final DeferredHolder<Item, DipChipItem> DIP_CHIP = registerDip(28);

    public static final DeferredHolder<Item, TooltipItem> DIP_SWITCH_4 = ITEMS.register(
            "dip_switch_4",
            () -> new TooltipItem(new Item.Properties().stacksTo(16), "tooltip.computerworks.dip_switch")
    );
    public static final DeferredHolder<Item, TooltipItem> DIP_SWITCH_8 = ITEMS.register(
            "dip_switch_8",
            () -> new TooltipItem(new Item.Properties().stacksTo(16), "tooltip.computerworks.dip_switch")
    );
    public static final DeferredHolder<Item, TooltipItem> SLIDE_SWITCH = ITEMS.register(
            "slide_switch",
            () -> new TooltipItem(new Item.Properties().stacksTo(16), "tooltip.computerworks.slide_switch")
    );

    static {
        for (int pins = 2; pins <= 26; pins += 2) {
            DIP_CHIPS.put(pins, registerDip(pins));
        }
        DIP_CHIPS.put(28, DIP_CHIP);
    }

    public static Item dipChip(int pins) {
        DeferredHolder<Item, DipChipItem> holder = DIP_CHIPS.get(pins);
        return holder == null ? DIP_CHIP.get() : holder.get();
    }

    private static DeferredHolder<Item, DipChipItem> registerDip(int pins) {
        String id = pins == 28 ? "dip_chip" : "dip_chip_" + pins;
        return ITEMS.register(id, () -> new DipChipItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    }

    private static DeferredHolder<Item, TooltipItem> material(String id, String tooltip) {
        return ITEMS.register(id, () -> new TooltipItem(new Item.Properties().stacksTo(64), tooltip));
    }

    private ModItems() {
    }
}
