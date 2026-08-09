package net.laslow.cropxp;

import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Consumer;
import net.laslow.cropxp.config.CropConfigEnvironment;
import net.laslow.cropxp.config.CropXPConfigManager;

public final class CropXPServices {
    private static CropXPConfigManager configManager;

    private CropXPServices() {
    }

    public static synchronized CropXPConfigManager initialize(
        Path configDirectory,
        CropConfigEnvironment environment,
        Consumer<String> warningLogger
    ) {
        if (configManager == null) {
            configManager = new CropXPConfigManager(
                Objects.requireNonNull(configDirectory, "configDirectory").resolve(CropXPCommon.CONFIG_FILE_NAME),
                environment,
                warningLogger
            );
            configManager.load();
        } else {
            configManager.load();
        }
        return configManager;
    }

    public static synchronized CropXPConfigManager config() {
        if (configManager == null) {
            throw new IllegalStateException("CropXP services have not been initialized.");
        }
        return configManager;
    }
}
