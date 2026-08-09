package net.laslow.cropxp.neoforge.network;

import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.network.CropXPProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ConfigUpdatePayload(long revision, String json) implements CustomPacketPayload {
    public static final Type<ConfigUpdatePayload> TYPE = NeoForgePayloadType.create(CropXPProtocol.UPDATE);
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigUpdatePayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG,
        ConfigUpdatePayload::revision,
        ByteBufCodecs.stringUtf8(CropXPCommon.MAX_CONFIG_BYTES),
        ConfigUpdatePayload::json,
        ConfigUpdatePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
