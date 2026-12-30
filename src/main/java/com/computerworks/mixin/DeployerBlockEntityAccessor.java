package com.computerworks.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;

import net.minecraft.world.item.ItemStack;

@Mixin(DeployerBlockEntity.class)
public interface DeployerBlockEntityAccessor {
    @Accessor(value = "heldItem", remap = false)
    ItemStack computerworks$getHeldItem();

    @Accessor(value = "heldItem", remap = false)
    void computerworks$setHeldItem(ItemStack stack);
}
