package net.laslow.cropxp.config;

import java.nio.file.Path;
import java.util.function.Consumer;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.CropXPServices;

/**
 * Edits this Minecraft installation's canonical CropXP JSON without requiring
 * a running world. A live integrated server is refreshed after a successful
 * write because it uses the same installation-global file.
 */
public final class CropXPLocalConfig {
    private final CropXPConfigManager manager;

    public CropXPLocalConfig(
        Path configDirectory,
        CropConfigEnvironment environment,
        Consumer<String> warningLogger
    ) {
        manager = new CropXPConfigManager(
            configDirectory.resolve(CropXPCommon.CONFIG_FILE_NAME),
            environment,
            warningLogger
        );
    }

    public synchronized CropXPConfigManager.Snapshot snapshot() {
        manager.load();
        return manager.snapshot(true);
    }

    public synchronized CropXPConfigManager.UpdateResult save(long revision, String json) {
        CropXPConfigManager.UpdateResult result = manager.applyUpdate(revision, json);
        if (result.success()) {
            refreshIntegratedServerIfPresent();
        }
        return result;
    }

    private static void refreshIntegratedServerIfPresent() {
        try {
            CropXPServices.config().load();
        } catch (IllegalStateException ignored) {
            // No integrated server is running. The next world load reads the file.
        }
    }
}
