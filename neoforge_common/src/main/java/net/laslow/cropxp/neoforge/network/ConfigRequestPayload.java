package net.laslow.cropxp.neoforge.network;

import net.laslow.cropxp.network.CropXPProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ConfigRequestPayload() implements CustomPacketPayload {
    public static final ConfigRequestPayload INSTANCE = new ConfigRequestPayload();
    public static final Type<ConfigRequestPayload> TYPE = NeoForgePayloadType.create(CropXPProtocol.REQUEST);
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigRequestPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
