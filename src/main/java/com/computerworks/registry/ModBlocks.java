package com.computerworks.registry;

import com.computerworks.ComputerWorks;
import com.computerworks.block.BreadboardBlock;
import com.computerworks.block.IcDraftingTableBlock;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK, ComputerWorks.MOD_ID);

    public static final DeferredHolder<Block, IcDraftingTableBlock> IC_DRAFTING_TABLE = BLOCKS.register(
            "ic_drafting_table",
            () -> new IcDraftingTableBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5F)
                    .sound(SoundType.WOOD)
                    .noOcclusion())
    );

    public static final DeferredHolder<Block, BreadboardBlock> BREADBOARD = BLOCKS.register(
            "breadboard",
            () -> new BreadboardBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(0.8F)
                    .sound(SoundType.WOOD)
                    .noOcclusion())
    );

    private ModBlocks() {
    }
}
