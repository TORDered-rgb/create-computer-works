package com.computerworks.client;

import com.computerworks.ComputerWorks;
import com.computerworks.network.BreadboardStatusPayload;
import com.computerworks.network.CompileResultPayload;
import com.computerworks.network.TemplateLibraryPayload;
import com.computerworks.registry.ModItems;
import com.computerworks.registry.ModMenus;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = ComputerWorks.MOD_ID, value = Dist.CLIENT)
public final class ComputerWorksClient {
    private ComputerWorksClient() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        TemplateLibraryPayload.CLIENT_HANDLER = ClientTemplateLibrary::accept;
        CompileResultPayload.CLIENT_HANDLER = payload -> {
            if (Minecraft.getInstance().screen instanceof IcDraftingTableScreen screen) {
                screen.acceptCompile(payload);
            }
        };
        BreadboardStatusPayload.CLIENT_HANDLER = payload -> {
            if (Minecraft.getInstance().screen instanceof BreadboardScreen screen) {
                screen.acceptStatus(payload.messageKey());
            }
        };
        event.register(ModMenus.IC_DRAFTING_TABLE.get(), IcDraftingTableScreen::new);
        event.register(ModMenus.BREADBOARD.get(), BreadboardScreen::new);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.computerworks.registry.ModBlockEntities.BREADBOARD.get(), BreadboardRenderer::new);
    }

    @SubscribeEvent
    public static void registerItemExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        var extensions = new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return DipChipItemRenderer.instance();
            }
        };
        event.registerItem(extensions, ModItems.DIP_CHIP.get());
        for (int pins = 2; pins <= 26; pins += 2) {
            event.registerItem(extensions, ModItems.dipChip(pins));
        }
    }

    @SubscribeEvent
    public static void registerDecorations(RegisterItemDecorationsEvent event) {
        event.register(ModItems.CHIP_BLUEPRINT.get(), new BlueprintDecorator());
        event.register(ModItems.DIP_CHIP.get(), new DipChipDecorator());
        for (int pins = 2; pins <= 26; pins += 2) {
            event.register(ModItems.dipChip(pins), new DipChipDecorator());
        }
    }
}
