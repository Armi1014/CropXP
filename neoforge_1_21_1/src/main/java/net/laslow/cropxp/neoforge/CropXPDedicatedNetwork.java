package net.laslow.cropxp.neoforge;

import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.network.CropXPProtocol;
import net.laslow.cropxp.neoforge.network.ConfigResultPayload;
import net.laslow.cropxp.neoforge.network.ConfigSnapshotPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@Mod(value = CropXPCommon.MOD_ID, dist = Dist.DEDICATED_SERVER)
public final class CropXPDedicatedNetwork {
    public CropXPDedicatedNetwork(IEventBus modEventBus, ModContainer ignored) {
        modEventBus.addListener(CropXPDedicatedNetwork::registerClientbound);
    }

    private static void registerClientbound(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(CropXPProtocol.VERSION).optional();
        registrar.playToClient(ConfigSnapshotPayload.TYPE, ConfigSnapshotPayload.STREAM_CODEC, (payload, context) -> { });
        registrar.playToClient(ConfigResultPayload.TYPE, ConfigResultPayload.STREAM_CODEC, (payload, context) -> { });
    }
}
