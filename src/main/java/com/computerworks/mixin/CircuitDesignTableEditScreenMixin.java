package com.computerworks.mixin;

import org.patryk3211.powergrid.circuits.editor.CircuitDesignTableEditScreen;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.computerworks.powergrid.DipChipComponent;
import com.computerworks.powergrid.PowerGridIntegration;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Copies the compiled program from the held DIP chip onto the component about to be placed. */
@Mixin(CircuitDesignTableEditScreen.class)
public abstract class CircuitDesignTableEditScreenMixin {
    @Shadow(remap = false)
    private PlacedComponent currentComponent;

    @Shadow(remap = false)
    private Slot selectedSlot;

    @Inject(method = "placeComponent(II)V", at = @At("HEAD"), remap = false)
    private void computerworks$stampProgram(int x, int y, CallbackInfo ci) {
        if (currentComponent == null || !currentComponent.has(DipChipComponent.PROGRAM)) {
            return;
        }
        ItemStack held = selectedSlot != null
                ? selectedSlot.getItem()
                : ((CircuitDesignTableEditScreen<?>) (Object) this).getMenu().getCarried();
        String program = PowerGridIntegration.programOf(held);
        if (!program.isEmpty()) {
            currentComponent.set(DipChipComponent.PROGRAM, program);
        }
    }
}
