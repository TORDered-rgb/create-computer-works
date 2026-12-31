package com.computerworks;

import org.slf4j.Logger;

import com.computerworks.blueprint.TemplateLibraryData;
import com.computerworks.network.TemplateActionPayload;
import com.computerworks.network.TemplateLibraryPayload;
import com.computerworks.network.UpdateBlueprintPayload;
import com.computerworks.registry.ModBlockEntities;
import com.computerworks.registry.ModBlocks;
import com.computerworks.registry.ModCreativeTabs;
import com.computerworks.registry.ModDataComponents;
import com.computerworks.registry.ModItems;
import com.computerworks.registry.ModMenus;
import com.mojang.logging.LogUtils;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@Mod(ComputerWorks.MOD_ID)
public class ComputerWorks {
    public static final String MOD_ID = "computerworks";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ComputerWorks(IEventBus modBus) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModDataComponents.DATA_COMPONENTS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        modBus.addListener(this::registerPayloads);
        modBus.addListener(this::registerCapabilities);
        NeoForge.EVENT_BUS.addListener(this::onPlayerLogin);
        if (ModList.get().isLoaded("powergrid")) {
            try {
                Class.forName("com.computerworks.powergrid.PowerGridIntegration")
                        .getMethod("register", IEventBus.class)
                        .invoke(null, modBus);
            } catch (ReflectiveOperationException exception) {
                LOGGER.error("Create: Power Grid is present, but the DIP chip component did not register", exception);
            }
        }
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(UpdateBlueprintPayload.TYPE, UpdateBlueprintPayload.STREAM_CODEC, UpdateBlueprintPayload::handle);
        registrar.playToServer(com.computerworks.network.UploadChunkPayload.TYPE, com.computerworks.network.UploadChunkPayload.STREAM_CODEC, com.computerworks.network.UploadChunkPayload::handle);
        registrar.playToServer(TemplateActionPayload.TYPE, TemplateActionPayload.STREAM_CODEC, TemplateActionPayload::handle);
        registrar.playToServer(com.computerworks.network.CompileBlueprintPayload.TYPE, com.computerworks.network.CompileBlueprintPayload.STREAM_CODEC, com.computerworks.network.CompileBlueprintPayload::handle);
        registrar.playToServer(com.computerworks.network.BlueprintSlotPayload.TYPE, com.computerworks.network.BlueprintSlotPayload.STREAM_CODEC, com.computerworks.network.BlueprintSlotPayload::handle);
        registrar.playToServer(com.computerworks.network.BreadboardActionPayload.TYPE, com.computerworks.network.BreadboardActionPayload.STREAM_CODEC, com.computerworks.network.BreadboardActionPayload::handle);
        registrar.playToClient(com.computerworks.network.BreadboardStatusPayload.TYPE, com.computerworks.network.BreadboardStatusPayload.STREAM_CODEC, com.computerworks.network.BreadboardStatusPayload::handle);
        registrar.playToClient(TemplateLibraryPayload.TYPE, TemplateLibraryPayload.STREAM_CODEC, TemplateLibraryPayload::handle);
        registrar.playToClient(com.computerworks.network.CompileResultPayload.TYPE, com.computerworks.network.CompileResultPayload.STREAM_CODEC, com.computerworks.network.CompileResultPayload::handle);
    }

    private void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TemplateLibraryData data = TemplateLibraryData.get(player.server);
            PacketDistributor.sendToPlayer(player, new TemplateLibraryPayload(data.bytes(player.getUUID())));
        }
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.IC_DRAFTING_TABLE.get(),
                (table, side) -> table.getInventory()
        );
    }
}
