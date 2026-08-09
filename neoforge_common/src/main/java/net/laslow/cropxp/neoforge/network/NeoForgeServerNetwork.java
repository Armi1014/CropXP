package net.laslow.cropxp.neoforge.network;

import net.laslow.cropxp.CropXPServices;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.laslow.cropxp.neoforge.NeoForgePermission;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class NeoForgeServerNetwork {
    private NeoForgeServerNetwork() {
    }

    public static void handleRequest(ConfigRequestPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
            || !context.listener().hasChannel(ConfigSnapshotPayload.TYPE)) {
            return;
        }

        CropXPConfigManager.Snapshot snapshot = CropXPServices.config().snapshot(NeoForgePermission.canEdit(player));
        context.reply(NeoForgePayloads.snapshotPayload(snapshot));
    }

    public static void handleUpdate(ConfigUpdatePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)
            || !context.listener().hasChannel(ConfigResultPayload.TYPE)) {
            return;
        }

        CropXPConfigManager.UpdateResult result;
        if (!NeoForgePermission.canEdit(player)) {
            long currentRevision = CropXPServices.config().snapshot(false).revision();
            result = CropXPConfigManager.UpdateResult.failure(
                currentRevision,
                "Dedicated-server settings must be edited in config/cropxp.json on the server."
            );
        } else {
            result = CropXPServices.config().applyUpdate(payload.revision(), payload.json());
        }
        context.reply(NeoForgePayloads.resultPayload(result));
    }
}
