package com.computerworks.registry;

import com.computerworks.ComputerWorks;
import com.computerworks.blockentity.BreadboardBlockEntity;
import com.computerworks.blockentity.IcDraftingTableBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ComputerWorks.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IcDraftingTableBlockEntity>> IC_DRAFTING_TABLE =
            BLOCK_ENTITIES.register("ic_drafting_table", () -> BlockEntityType.Builder.of(
                    IcDraftingTableBlockEntity::new,
                    ModBlocks.IC_DRAFTING_TABLE.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BreadboardBlockEntity>> BREADBOARD =
            BLOCK_ENTITIES.register("breadboard", () -> BlockEntityType.Builder.of(
                    BreadboardBlockEntity::new,
                    ModBlocks.BREADBOARD.get()
            ).build(null));

    private ModBlockEntities() {
    }
}
