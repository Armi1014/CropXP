package net.laslow.cropxp.neoforge;

import net.laslow.cropxp.network.CropXPProtocol;
import net.laslow.cropxp.neoforge.network.ConfigRequestPayload;
import net.laslow.cropxp.neoforge.network.ConfigResultPayload;
import net.laslow.cropxp.neoforge.network.ConfigSnapshotPayload;
import net.laslow.cropxp.neoforge.network.ConfigUpdatePayload;
import net.laslow.cropxp.neoforge.network.NeoForgeServerNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class NeoForgeNetworkRegistration {
    private NeoForgeNetworkRegistration() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(NeoForgeNetworkRegistration::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(CropXPProtocol.VERSION).optional();
        registrar.playToServer(ConfigRequestPayload.TYPE, ConfigRequestPayload.STREAM_CODEC, NeoForgeServerNetwork::handleRequest);
        registrar.playToServer(ConfigUpdatePayload.TYPE, ConfigUpdatePayload.STREAM_CODEC, NeoForgeServerNetwork::handleUpdate);
        registrar.playToClient(ConfigSnapshotPayload.TYPE, ConfigSnapshotPayload.STREAM_CODEC);
        registrar.playToClient(ConfigResultPayload.TYPE, ConfigResultPayload.STREAM_CODEC);
    }
}
