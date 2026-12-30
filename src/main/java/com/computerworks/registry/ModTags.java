package com.computerworks.registry;

import com.computerworks.ComputerWorks;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class ModTags {
    public static final TagKey<Item> PACKAGE_PINS = TagKey.create(
            Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "package_pins")
    );

    private ModTags() {
    }
}
