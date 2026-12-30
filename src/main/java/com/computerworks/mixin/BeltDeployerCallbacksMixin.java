package com.computerworks.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.computerworks.silicon.SiliconProcessing;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Deploying recipes cannot copy wafer area or a compiled program. When the held
 * item and the depot item are one of our steps, write the data-bearing result.
 */
@Mixin(BeltDeployerCallbacks.class)
public abstract class BeltDeployerCallbacksMixin {
    @Inject(method = "activate", at = @At("HEAD"), cancellable = true, remap = false)
    private static void computerworks$applySilicon(
            TransportedItemStack transported,
            TransportedItemStackHandlerBehaviour handler,
            DeployerBlockEntity deployer,
            Recipe<?> recipe,
            CallbackInfo ci
    ) {
        DeployerFakePlayer player = deployer.getPlayer();
        if (player == null) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        SiliconProcessing.DeployResult result = SiliconProcessing.deploy(transported.stack, held);
        if (result == null) {
            return;
        }
        ci.cancel();
        if (!result.consumed()) {
            return;
        }
        TransportedItemStack leftover = transported.copy();
        leftover.stack.shrink(1);
        List<TransportedItemStack> outputs = new ArrayList<>();
        for (ItemStack output : result.outputs()) {
            TransportedItemStack copy = transported.copy();
            copy.stack = output.copy();
            outputs.add(copy);
        }
        if (outputs.isEmpty()) {
            handler.handleProcessingOnItem(transported, TransportedItemStackHandlerBehaviour.TransportedResult.convertTo(leftover));
        } else {
            handler.handleProcessingOnItem(
                    transported,
                    TransportedItemStackHandlerBehaviour.TransportedResult.convertToAndLeaveHeld(outputs, leftover)
            );
        }
        if (!result.keepHeld()) {
            held.shrink(1);
            if (held.isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            ((DeployerBlockEntityAccessor) deployer).computerworks$setHeldItem(player.getMainHandItem());
            deployer.setChanged();
        }
    }
}
