package net.laslow.cropxp.neoforge.client;

import net.laslow.cropxp.neoforge.client.gui.CropXPConfigScreen;
import net.laslow.cropxp.neoforge.network.ConfigRequestPayload;
import net.laslow.cropxp.neoforge.network.ConfigResultPayload;
import net.laslow.cropxp.neoforge.network.ConfigSnapshotPayload;
import net.laslow.cropxp.neoforge.network.ConfigUpdatePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

public final class NeoForgeClientTransport {
    private NeoForgeClientTransport() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(NeoForgeClientTransport::registerClientHandlers);
    }

    public static boolean requestConfig() {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(ConfigRequestPayload.TYPE)) {
            return false;
        }
        ClientPacketDistributor.sendToServer(ConfigRequestPayload.INSTANCE);
        return true;
    }

    public static boolean sendUpdate(long revision, String json) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(ConfigUpdatePayload.TYPE)) {
            return false;
        }
        ClientPacketDistributor.sendToServer(new ConfigUpdatePayload(revision, json));
        return true;
    }

    private static void registerClientHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(ConfigSnapshotPayload.TYPE, (payload, context) ->
            CropXPConfigScreen.receiveSnapshot(
                payload.revision(), payload.canEdit(), payload.json(), payload.warnings(), payload.unavailableReason()
            )
        );
        event.register(ConfigResultPayload.TYPE, (payload, context) ->
            CropXPConfigScreen.receiveResult(
                payload.success(), payload.revision(), payload.json(), payload.message(), payload.warnings()
            )
        );
    }
}
