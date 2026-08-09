package net.laslow.cropxp.neoforge.client;

import net.laslow.cropxp.config.CropXPLocalConfig;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.laslow.cropxp.neoforge.NeoForgeCropConfigEnvironment;
import net.neoforged.fml.loading.FMLPaths;

public final class NeoForgeLocalConfig {
    private static final CropXPLocalConfig LOCAL = new CropXPLocalConfig(
        FMLPaths.CONFIGDIR.get(),
        new NeoForgeCropConfigEnvironment(),
        message -> System.err.println("[CropXP] " + message)
    );

    private NeoForgeLocalConfig() {
    }

    public static CropXPConfigManager.Snapshot snapshot() {
        return LOCAL.snapshot();
    }

    public static CropXPConfigManager.UpdateResult save(long revision, String json) {
        return LOCAL.save(revision, json);
    }
}
