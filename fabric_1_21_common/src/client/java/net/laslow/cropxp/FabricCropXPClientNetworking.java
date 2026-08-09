package net.laslow.cropxp;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.laslow.cropxp.client.FabricConfigScreenController;

public final class FabricCropXPClientNetworking {
    private FabricCropXPClientNetworking() {
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(FabricCropXPNetworking.SnapshotPayload.ID, (payload, context) ->
            FabricConfigScreenController.openSnapshot(
                payload.json(),
                payload.revision(),
                payload.canEdit(),
                payload.warnings(),
                payload.unavailableReason()
            )
        );
        ClientPlayNetworking.registerGlobalReceiver(FabricCropXPNetworking.ResultPayload.ID, (payload, context) ->
            FabricConfigScreenController.handleSaveResult(payload.success(), payload.message())
        );
    }

    public static boolean requestSnapshot() {
        if (!ClientPlayNetworking.canSend(FabricCropXPNetworking.RequestPayload.ID)) {
            return false;
        }
        ClientPlayNetworking.send(FabricCropXPNetworking.RequestPayload.INSTANCE);
        return true;
    }

    public static void sendUpdate(long revision, String json) {
        if (!ClientPlayNetworking.canSend(FabricCropXPNetworking.UpdatePayload.ID)) {
            FabricConfigScreenController.handleSaveResult(false, "The server does not accept CropXP configuration updates.");
            return;
        }
        ClientPlayNetworking.send(new FabricCropXPNetworking.UpdatePayload(revision, json));
    }
}
