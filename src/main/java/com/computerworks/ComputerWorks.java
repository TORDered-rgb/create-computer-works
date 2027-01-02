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
        NeoForge.EVENT_BUS.addListener(this::onBreadboardBreak);
        com.computerworks.blueprint.LidImages.ensureFolder(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get());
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

    private void onBreadboardBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof com.computerworks.blockentity.BreadboardBlockEntity board)) {
            return;
        }
        if (board.boardCount() <= 1) {
            return;
        }
        net.minecraft.world.phys.Vec3 eye = event.getPlayer().getEyePosition();
        net.minecraft.world.phys.Vec3 look = event.getPlayer().getViewVector(1.0F);
        int best = -1;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < board.boardCount(); i++) {
            com.computerworks.breadboard.BreadboardMount.Box box = board.boards().get(i).box();
            double dist = rayBox(eye, look, event.getPos(), box);
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        if (best < 0) {
            best = 0;
        }
        event.setCanceled(true);
        if (!event.getLevel().isClientSide()) {
            board.removeBoard(best);
        }
    }

    private static double rayBox(net.minecraft.world.phys.Vec3 eye, net.minecraft.world.phys.Vec3 look, net.minecraft.core.BlockPos pos, com.computerworks.breadboard.BreadboardMount.Box box) {
        double best = Double.MAX_VALUE;
        for (int step = 0; step <= 32; step++) {
            double t = step * 0.2;
            double x = (eye.x + look.x * t - pos.getX()) * 16.0;
            double y = (eye.y + look.y * t - pos.getY()) * 16.0;
            double z = (eye.z + look.z * t - pos.getZ()) * 16.0;
            if (box.contains(x, y, z)) {
                return t;
            }
            best = Math.min(best, box.distanceSq(x, y, z) + t);
        }
        return best > 8 ? Double.MAX_VALUE : best;
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                ModBlockEntities.IC_DRAFTING_TABLE.get(),
                (table, side) -> table.getInventory()
        );
    }
}
