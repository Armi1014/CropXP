package net.laslow.cropxp.neoforge.network;

import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.network.CropXPProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ConfigResultPayload(
    boolean success,
    long revision,
    String json,
    String message,
    String warnings
) implements CustomPacketPayload {
    private static final int MESSAGE_LIMIT = 8_192;

    public static final Type<ConfigResultPayload> TYPE = NeoForgePayloadType.create(CropXPProtocol.RESULT);
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigResultPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL,
        ConfigResultPayload::success,
        ByteBufCodecs.VAR_LONG,
        ConfigResultPayload::revision,
        ByteBufCodecs.stringUtf8(CropXPCommon.MAX_CONFIG_BYTES),
        ConfigResultPayload::json,
        ByteBufCodecs.stringUtf8(MESSAGE_LIMIT),
        ConfigResultPayload::message,
        ByteBufCodecs.stringUtf8(MESSAGE_LIMIT),
        ConfigResultPayload::warnings,
        ConfigResultPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
