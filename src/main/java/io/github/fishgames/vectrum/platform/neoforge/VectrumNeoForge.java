package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.Modules;
import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.command.VectrumCommands;
import io.github.fishgames.vectrum.core.transport.TransportType;
import io.github.fishgames.vectrum.datagen.VectrumDataGen;
import io.github.fishgames.vectrum.gui.EndpointMenu;
import io.github.fishgames.vectrum.gui.PipeMenu;
import io.github.fishgames.vectrum.platform.neoforge.ars.ArsCompat;
import io.github.fishgames.vectrum.platform.neoforge.mekanism.MekanismCompat;
import io.github.fishgames.vectrum.registry.ModBlockEntities;
import io.github.fishgames.vectrum.registry.ModMenus;
import io.github.fishgames.vectrum.registry.Registration;
import io.github.fishgames.vectrum.transfer.Ports;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.InterModEnqueueEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.concurrent.CompletableFuture;

/** NeoForge 1.21 entry point ({@code net.neoforged.*} API). */
@Mod(Vectrum.MOD_ID)
public final class VectrumNeoForge {
    public VectrumNeoForge(IEventBus modBus) {
        Ports.setFinder(TransportType.ITEM, NeoForgeItemPorts::find);
        Ports.setFinder(TransportType.FLUID, NeoForgeFluidPorts::find);
        Ports.setFinder(TransportType.ENERGY, NeoForgeEnergyPorts::find);
        // Gas and heat modules
        if (ModList.get().isLoaded("mekanism")) {
            Modules.setGas(MekanismCompat.initGas());
            Modules.setHeat(MekanismCompat.initHeat());
        }
        // Source module
        if (ModList.get().isLoaded("ars_nouveau")) {
            Modules.setSource(ArsCompat.init());
        }
        ModMenus.setEndpointFactory(() -> IMenuTypeExtension.create((id, inventory, buffer) -> new EndpointMenu(id, inventory)));
        ModMenus.setPipeFactory(() -> IMenuTypeExtension.create((id, inventory, buffer) -> new PipeMenu(id, inventory)));
        Vectrum.init();
        NeoForgeNet.init(modBus);
        modBus.addListener(VectrumNeoForge::onRegister);
        modBus.addListener(VectrumNeoForge::onGatherData);
        modBus.addListener(VectrumNeoForge::onRegisterCapabilities);
        modBus.addListener(VectrumNeoForge::onEnqueueMessages);
        NeoForge.EVENT_BUS.addListener(VectrumNeoForge::onRegisterCommands);
        NeoForgeWrenchInterop.register();
    }

    private static void onEnqueueMessages(InterModEnqueueEvent event) {
        if (ModList.get().isLoaded("theoneprobe")) {
            TopCompat.register();
        }
    }

    private static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.RELAY.get(),
                (relay, side) -> side == null ? null : new NeoForgeRelayStorage(relay, side));
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        VectrumCommands.register(event.getDispatcher());
    }

    private static void onRegister(RegisterEvent event) {
        bind(event, Registries.BLOCK);
        bind(event, Registries.ITEM);
        bind(event, Registries.CREATIVE_MODE_TAB);
        bind(event, Registries.MENU);
        bind(event, Registries.BLOCK_ENTITY_TYPE);
    }

    private static <T> void bind(RegisterEvent event, ResourceKey<? extends Registry<T>> registry) {
        event.register(registry, helper -> Registration.apply(registry, (id, value) -> helper.register(id, value)));
    }

    private static void onGatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        CompletableFuture<HolderLookup.Provider> registries = event.getLookupProvider();

        for (VectrumDataGen.Entry entry : VectrumDataGen.PROVIDERS) {
            boolean run = entry.client() ? event.includeClient() : event.includeServer();
            generator.addProvider(run, entry.factory().create(output, registries));
        }
    }
}
