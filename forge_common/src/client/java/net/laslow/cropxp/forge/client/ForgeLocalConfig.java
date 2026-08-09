package net.laslow.cropxp.forge.client;

import net.laslow.cropxp.config.CropXPLocalConfig;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.laslow.cropxp.forge.ForgeCropConfigEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

final class ForgeLocalConfig {
    private static final CropXPLocalConfig LOCAL = new CropXPLocalConfig(
        FMLPaths.CONFIGDIR.get(),
        new ForgeCropConfigEnvironment(),
        message -> System.err.println("[CropXP] " + message)
    );

    private ForgeLocalConfig() {
    }

    static CropXPConfigManager.Snapshot snapshot() {
        return LOCAL.snapshot();
    }

    static CropXPConfigManager.UpdateResult save(long revision, String json) {
        return LOCAL.save(revision, json);
    }
}
