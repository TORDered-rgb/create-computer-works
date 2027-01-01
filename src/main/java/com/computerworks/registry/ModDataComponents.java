package com.computerworks.registry;

import com.computerworks.ComputerWorks;
import com.computerworks.component.BreadboardContents;
import com.computerworks.component.ChipBlueprintComponent;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.component.PackageComponent;
import com.computerworks.component.WaferComponent;
import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ComputerWorks.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ChipBlueprintComponent>> BLUEPRINT =
            DATA_COMPONENTS.registerComponentType("chip_blueprint", builder -> builder
                    .persistent(ChipBlueprintComponent.CODEC)
                    .networkSynchronized(ChipBlueprintComponent.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompiledChipComponent>> COMPILED_CHIP =
            DATA_COMPONENTS.registerComponentType("compiled_chip", builder -> builder
                    .persistent(CompiledChipComponent.CODEC)
                    .networkSynchronized(CompiledChipComponent.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WaferComponent>> WAFER =
            DATA_COMPONENTS.registerComponentType("wafer", builder -> builder
                    .persistent(WaferComponent.CODEC)
                    .networkSynchronized(WaferComponent.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<PackageComponent>> PACKAGE =
            DATA_COMPONENTS.registerComponentType("package", builder -> builder
                    .persistent(PackageComponent.CODEC)
                    .networkSynchronized(PackageComponent.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<BreadboardContents>> BREADBOARD_CONTENTS =
            DATA_COMPONENTS.registerComponentType("breadboard_contents", builder -> builder
                    .persistent(BreadboardContents.CODEC)
                    .networkSynchronized(BreadboardContents.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> BURNT =
            DATA_COMPONENTS.registerComponentType("burnt", builder -> builder
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));

    private ModDataComponents() {
    }
}
