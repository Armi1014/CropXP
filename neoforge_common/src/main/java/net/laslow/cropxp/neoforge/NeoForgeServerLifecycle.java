package net.laslow.cropxp.neoforge;

import com.mojang.logging.LogUtils;
import net.laslow.cropxp.CropXPServices;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

public final class NeoForgeServerLifecycle {
    private static final Logger LOGGER = LogUtils.getLogger();

    @SubscribeEvent
    public void onServerAboutToStart(ServerAboutToStartEvent event) {
        CropXPServices.initialize(
            FMLPaths.CONFIGDIR.get(),
            new NeoForgeCropConfigEnvironment(),
            message -> LOGGER.warn("[CropXP] {}", message)
        );
    }
}
