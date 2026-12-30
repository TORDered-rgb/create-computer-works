package com.computerworks.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.computerworks.silicon.SiliconProcessing;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import com.simibubi.create.foundation.blockEntity.SyncedBlockEntity;

import net.minecraft.world.item.ItemStack;

/**
 * Create's saw only starts when a cutting recipe matches, and then it cuts the
 * whole stack. An exposed wafer has no static recipe, so this starts the cut and
 * writes one die plus the remaining wafer.
 */
@Mixin(SawBlockEntity.class)
public abstract class SawBlockEntityMixin {
    @Shadow(remap = false)
    public ProcessingInventory inventory;

    @Inject(method = "start", at = @At("HEAD"), cancellable = true, remap = false)
    private void computerworks$startWafer(ItemStack stack, CallbackInfo ci) {
        if (!SiliconProcessing.canCut(inventory.getStackInSlot(0))) {
            return;
        }
        inventory.recipeDuration = 50f;
        inventory.remainingTime = 50f;
        inventory.appliedRecipe = false;
        ((SyncedBlockEntity) (Object) this).sendData();
        ci.cancel();
    }

    @Inject(method = "applyRecipe", at = @At("HEAD"), cancellable = true, remap = false)
    private void computerworks$cutWafer(CallbackInfo ci) {
        ItemStack input = inventory.getStackInSlot(0);
        if (!SiliconProcessing.isPolishedWafer(input)) {
            return;
        }
        List<ItemStack> outputs = SiliconProcessing.cutOne(input);
        inventory.clear();
        int slot = 1;
        for (ItemStack output : outputs) {
            if (slot >= inventory.getSlots()) {
                break;
            }
            inventory.setStackInSlot(slot, output);
            slot++;
        }
        ci.cancel();
    }
}
