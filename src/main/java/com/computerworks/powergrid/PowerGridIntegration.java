package com.computerworks.powergrid;

import com.computerworks.ComputerWorks;
import com.computerworks.registry.ModItems;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import org.patryk3211.powergrid.circuits.components.Component;
import org.patryk3211.powergrid.circuits.components.ComponentRegistry;

/** Registers the DIP chip into Power Grid's component registry. Loaded only when Power Grid is present. */
public final class PowerGridIntegration {
    public static final ResourceLocation COMPONENT_ID = ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "dip_chip");
    private static final ResourceKey<Registry<Component>> COMPONENTS =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("powergrid", "components"));

    private PowerGridIntegration() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(PowerGridIntegration::onRegister);
        NeoForge.EVENT_BUS.addListener(PowerGridIntegration::onServerStarted);
    }

    private static void onRegister(RegisterEvent event) {
        event.register(COMPONENTS, helper -> {
            for (int pins = 2; pins <= com.computerworks.blueprint.DipPackage.MAX_PINS; pins += 2) {
                helper.register(componentId(pins), new DipChipComponent(DipChipComponent.footprint(pins), pins));
            }
        });
    }

    public static ResourceLocation componentId(int pins) {
        if (pins == com.computerworks.blueprint.DipPackage.PINS) {
            return COMPONENT_ID;
        }
        return ResourceLocation.fromNamespaceAndPath(ComputerWorks.MOD_ID, "dip_chip_" + pins);
    }

    private static void onServerStarted(ServerStartedEvent event) {
        for (int pins = 2; pins <= com.computerworks.blueprint.DipPackage.MAX_PINS; pins += 2) {
            var id = componentId(pins);
            Component component = ComponentRegistry.get(id);
            var item = component == null ? null : ComponentRegistry.getItem(event.getServer().overworld(), component);
            ComputerWorks.LOGGER.info("DIP-{} board component {} mounts as {}", pins, id, item);
        }
    }

    public static String programOf(net.minecraft.world.item.ItemStack stack) {
        var data = stack.get(com.computerworks.registry.ModDataComponents.COMPILED_CHIP.get());
        if (data == null || !(stack.getItem() instanceof com.computerworks.item.DipChipItem)) {
            return "";
        }
        return com.computerworks.blueprint.CompiledChipCodec.toBase64(data.chip());
    }
}
