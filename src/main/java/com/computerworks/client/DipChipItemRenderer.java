package com.computerworks.client;

import com.computerworks.blueprint.CompiledChip;
import com.computerworks.component.CompiledChipComponent;
import com.computerworks.registry.ModDataComponents;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

/** Draws lid markings on a DIP chip held in hand, dropped, or shown in a frame. */
public final class DipChipItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static DipChipItemRenderer instance;

    public static DipChipItemRenderer instance() {
        if (instance == null) {
            instance = new DipChipItemRenderer();
        }
        return instance;
    }

    private DipChipItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getItemRenderer().getModel(stack, minecraft.level, minecraft.player, 0);
        minecraft.getItemRenderer().render(stack, context, false, pose, buffers, light, overlay, model);
        CompiledChipComponent data = stack.get(ModDataComponents.COMPILED_CHIP.get());
        if (data == null || data.chip().markings().isEmpty()) {
            return;
        }
        CompiledChip chip = data.chip();
        pose.pushPose();
        // Generated item models sit in the 0..1 square. Keep the pin-1 notch clear.
        pose.translate(0.28f, 0.22f, 0.54f);
        pose.scale(0.44f, 0.56f, 1f);
        LidItemMarks.draw(pose, buffers, light, chip.markings(), FMLPaths.CONFIGDIR.get());
        pose.popPose();
    }
}
