package com.computerworks.mixin;

import org.patryk3211.powergrid.circuits.circuitboard.IncompleteCircuitItem;
import org.patryk3211.powergrid.circuits.schematic.CircuitSchematic;
import org.patryk3211.powergrid.circuits.schematic.PlacedComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.computerworks.powergrid.DipChipComponent;
import com.computerworks.powergrid.PowerGridIntegration;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * Power Grid assembly counts parts by type and does not copy item data. When a compiled chip
 * is inserted, stamp its program onto the next unprogrammed DIP on that schematic.
 */
@Mixin(IncompleteCircuitItem.class)
public abstract class IncompleteCircuitItemMixin {
    @Inject(method = "insert", at = @At("RETURN"), remap = false)
    private static void computerworks$stampInsertedChip(
            Level level,
            ItemStack circuit,
            ItemStack component,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        ItemStack result = cir.getReturnValue();
        String program = PowerGridIntegration.programOf(component);
        if (result == null || program.isEmpty() || !result.has(DataComponents.CUSTOM_DATA)) {
            return;
        }
        CompoundTag tag = result.get(DataComponents.CUSTOM_DATA).copyTag();
        if (!tag.contains("Schematic")) {
            return;
        }
        CircuitSchematic schematic = CircuitSchematic.fromNbt(level.registryAccess(), tag.getCompound("Schematic"));
        boolean stamped = false;
        for (PlacedComponent placed : schematic.components()) {
            if (!placed.has(DipChipComponent.PROGRAM)) {
                continue;
            }
            String existing = placed.get(DipChipComponent.PROGRAM);
            if (existing == null || existing.isEmpty()) {
                placed.set(DipChipComponent.PROGRAM, program);
                stamped = true;
                break;
            }
        }
        if (!stamped) {
            return;
        }
        tag.put("Schematic", schematic.serializeNbt(level.registryAccess()));
        result.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
}
