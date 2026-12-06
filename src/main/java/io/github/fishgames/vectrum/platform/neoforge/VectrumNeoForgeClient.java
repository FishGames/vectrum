package io.github.fishgames.vectrum.platform.neoforge;

import io.github.fishgames.vectrum.Vectrum;
import io.github.fishgames.vectrum.client.EndpointScreen;
import io.github.fishgames.vectrum.client.PipeScreen;
import io.github.fishgames.vectrum.client.ProbeClient;
import io.github.fishgames.vectrum.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client setup: screen registration. */
@EventBusSubscriber(modid = Vectrum.MOD_ID, value = Dist.CLIENT)
public final class VectrumNeoForgeClient {
    private VectrumNeoForgeClient() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ProbeClient.init();
    }

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.ENDPOINT.get(), EndpointScreen::new);
        event.register(ModMenus.PIPE.get(), PipeScreen::new);
    }
}
