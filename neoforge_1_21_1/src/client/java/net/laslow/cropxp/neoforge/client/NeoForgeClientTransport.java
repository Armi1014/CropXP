package net.laslow.cropxp.neoforge.client;

import net.laslow.cropxp.network.CropXPProtocol;
import net.laslow.cropxp.neoforge.client.gui.CropXPConfigScreen;
import net.laslow.cropxp.neoforge.network.ConfigRequestPayload;
import net.laslow.cropxp.neoforge.network.ConfigResultPayload;
import net.laslow.cropxp.neoforge.network.ConfigSnapshotPayload;
import net.laslow.cropxp.neoforge.network.ConfigUpdatePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class NeoForgeClientTransport {
    private NeoForgeClientTransport() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(NeoForgeClientTransport::registerClientbound);
    }

    public static boolean requestConfig() {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(ConfigRequestPayload.TYPE)) {
            return false;
        }
        PacketDistributor.sendToServer(ConfigRequestPayload.INSTANCE);
        return true;
    }

    public static boolean sendUpdate(long revision, String json) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(ConfigUpdatePayload.TYPE)) {
            return false;
        }
        PacketDistributor.sendToServer(new ConfigUpdatePayload(revision, json));
        return true;
    }

    private static void registerClientbound(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(CropXPProtocol.VERSION).optional();
        registrar.playToClient(ConfigSnapshotPayload.TYPE, ConfigSnapshotPayload.STREAM_CODEC, (payload, context) ->
            CropXPConfigScreen.receiveSnapshot(
                payload.revision(), payload.canEdit(), payload.json(), payload.warnings(), payload.unavailableReason()
            )
        );
        registrar.playToClient(ConfigResultPayload.TYPE, ConfigResultPayload.STREAM_CODEC, (payload, context) ->
            CropXPConfigScreen.receiveResult(
                payload.success(), payload.revision(), payload.json(), payload.message(), payload.warnings()
            )
        );
    }
}
