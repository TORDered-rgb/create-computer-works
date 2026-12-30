package com.computerworks.silicon;

import java.util.ArrayList;
import java.util.List;

import com.computerworks.blueprint.ChipCompiler;
import com.computerworks.blueprint.ChipLayout;
import com.computerworks.blueprint.PackageJob;
import com.computerworks.blueprint.WaferStock;
import com.computerworks.component.ChipBlueprintComponent;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.component.PackageComponent;
import com.computerworks.component.WaferComponent;
import com.computerworks.item.WaferItem;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;
import com.computerworks.registry.ModTags;

import net.minecraft.world.item.ItemStack;

/**
 * Data-dependent Create steps. Plain recipes cover crushing, blasting, cutting,
 * polishing, and pressing. Exposure, wafer cutting, and packaging copy chip data.
 */
public final class SiliconProcessing {
    private SiliconProcessing() {
    }

    public record DeployResult(List<ItemStack> outputs, boolean keepHeld, boolean consumed) {
    }

    public static boolean isPolishedWafer(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModItems.POLISHED_SILICON_WAFER.get());
    }

    public static boolean canCut(ItemStack stack) {
        if (!isPolishedWafer(stack)) {
            return false;
        }
        WaferStock stock = WaferItem.data(stack).stock();
        return stock.canCut() && stack.get(ModDataComponents.COMPILED_CHIP.get()) != null;
    }

    /** Cut one die from one wafer in the stack. The rest of the stack stays exposed. */
    public static List<ItemStack> cutOne(ItemStack stack) {
        List<ItemStack> outputs = new ArrayList<>();
        if (!canCut(stack)) {
            outputs.add(stack.copy());
            return outputs;
        }
        ItemStack wafer = stack.copyWithCount(1);
        WaferStock.Cut cut = WaferItem.data(wafer).stock().cut();
        CompiledChipComponent program = wafer.get(ModDataComponents.COMPILED_CHIP.get());
        ItemStack die = new ItemStack(ModItems.BARE_DIE.get());
        die.set(ModDataComponents.COMPILED_CHIP.get(), program);
        outputs.add(die);
        if (cut.remainder().remainingHundredths() > 0) {
            ItemStack remainder = new ItemStack(ModItems.POLISHED_SILICON_WAFER.get());
            remainder.set(ModDataComponents.WAFER.get(), WaferComponent.of(cut.remainder()));
            outputs.add(remainder);
        }
        if (stack.getCount() > 1) {
            outputs.add(stack.copyWithCount(stack.getCount() - 1));
        }
        return outputs;
    }

    /**
     * @return null when the pair is not one of our deployer steps
     */
    public static DeployResult deploy(ItemStack processed, ItemStack held) {
        if (processed.isEmpty() || held.isEmpty()) {
            return null;
        }
        if (isPolishedWafer(processed) && held.is(ModItems.CHIP_BLUEPRINT.get())) {
            return expose(processed, held);
        }
        if (processed.is(ModItems.CHIP_BASE.get()) && held.is(ModItems.BARE_DIE.get())) {
            return placeDie(processed, held);
        }
        if (processed.is(ModItems.UNFINISHED_PACKAGE.get()) && held.is(ModTags.PACKAGE_PINS)) {
            return addPin(processed);
        }
        if (processed.is(ModItems.UNFINISHED_PACKAGE.get()) && held.is(ModItems.CHIP_LID.get())) {
            return closeLid(processed);
        }
        return null;
    }

    private static DeployResult expose(ItemStack waferStack, ItemStack blueprint) {
        ItemStack wafer = waferStack.copyWithCount(1);
        WaferStock stock = WaferItem.data(wafer).stock();
        CompiledChipComponent program = compiledBlueprint(blueprint);
        if (program == null) {
            return refuse(waferStack);
        }
        int die;
        try {
            die = ChipLayout.fromBytes(program.chip().topology()).size();
        } catch (RuntimeException exception) {
            return refuse(waferStack);
        }
        if (!stock.canExpose(die)) {
            return refuse(waferStack);
        }
        ItemStack exposed = wafer.copy();
        exposed.set(ModDataComponents.WAFER.get(), WaferComponent.of(stock.expose(die)));
        exposed.set(ModDataComponents.COMPILED_CHIP.get(), program);
        return one(waferStack, exposed, true);
    }

    private static DeployResult placeDie(ItemStack base, ItemStack die) {
        CompiledChipComponent program = die.get(ModDataComponents.COMPILED_CHIP.get());
        if (program == null) {
            return refuse(base);
        }
        ItemStack unfinished = new ItemStack(ModItems.UNFINISHED_PACKAGE.get());
        unfinished.set(ModDataComponents.COMPILED_CHIP.get(), program);
        unfinished.set(ModDataComponents.PACKAGE.get(), PackageComponent.of(PackageJob.start(program.chip().packagePins())));
        return one(base, unfinished, false);
    }

    private static DeployResult addPin(ItemStack stack) {
        PackageComponent progress = stack.get(ModDataComponents.PACKAGE.get());
        CompiledChipComponent program = stack.get(ModDataComponents.COMPILED_CHIP.get());
        if (progress == null || program == null || !progress.job().canAddPin()) {
            return refuse(stack);
        }
        ItemStack next = stack.copyWithCount(1);
        next.set(ModDataComponents.PACKAGE.get(), PackageComponent.of(progress.job().addPin()));
        return one(stack, next, false);
    }

    private static DeployResult closeLid(ItemStack stack) {
        PackageComponent progress = stack.get(ModDataComponents.PACKAGE.get());
        CompiledChipComponent program = stack.get(ModDataComponents.COMPILED_CHIP.get());
        if (progress == null || program == null || !progress.job().readyForLid()) {
            return refuse(stack);
        }
        ItemStack chip = new ItemStack(ModItems.dipChip(program.chip().packagePins()));
        chip.set(ModDataComponents.COMPILED_CHIP.get(), program);
        return one(stack, chip, false);
    }

    /** The deployer accepts a blueprint only after it has been compiled. An uncompiled draft is refused. */
    private static CompiledChipComponent compiledBlueprint(ItemStack blueprint) {
        CompiledChipComponent stored = blueprint.get(ModDataComponents.COMPILED_CHIP.get());
        ChipBlueprintComponent data = blueprint.get(ModDataComponents.BLUEPRINT.get());
        if (stored == null || data == null) {
            return null;
        }
        ChipCompiler.Result result = ChipCompiler.compile(data.name(), data.layout());
        if (!result.ok()) {
            return null;
        }
        return stored;
    }

    private static DeployResult refuse(ItemStack processed) {
        return new DeployResult(List.of(), true, false);
    }

    private static DeployResult one(ItemStack processed, ItemStack output, boolean keepHeld) {
        List<ItemStack> outputs = new ArrayList<>();
        outputs.add(output);
        if (processed.getCount() > 1) {
            outputs.add(processed.copyWithCount(processed.getCount() - 1));
        }
        return new DeployResult(outputs, keepHeld, true);
    }
}
