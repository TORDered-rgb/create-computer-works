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
    public static void registerDecorations(RegisterItemDecorationsEvent event) {
        event.register(ModItems.CHIP_BLUEPRINT.get(), new BlueprintDecorator());
    }
}
