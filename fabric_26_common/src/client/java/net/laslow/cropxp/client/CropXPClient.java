package net.laslow.cropxp.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.laslow.cropxp.FabricCropXPClientNetworking;

public final class CropXPClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricCropXPClientNetworking.registerClient();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> FabricConfigScreenController.clear());
    }
}
