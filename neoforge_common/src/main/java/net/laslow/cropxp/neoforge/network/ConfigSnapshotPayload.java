package net.laslow.cropxp.neoforge.network;

import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.network.CropXPProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ConfigSnapshotPayload(
    long revision,
    boolean canEdit,
    String json,
    String warnings,
    String unavailableReason
) implements CustomPacketPayload {
    private static final int MESSAGE_LIMIT = 8_192;

    public static final Type<ConfigSnapshotPayload> TYPE = NeoForgePayloadType.create(CropXPProtocol.SNAPSHOT);
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigSnapshotPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG,
        ConfigSnapshotPayload::revision,
        ByteBufCodecs.BOOL,
        ConfigSnapshotPayload::canEdit,
        ByteBufCodecs.stringUtf8(CropXPCommon.MAX_CONFIG_BYTES),
        ConfigSnapshotPayload::json,
        ByteBufCodecs.stringUtf8(MESSAGE_LIMIT),
        ConfigSnapshotPayload::warnings,
        ByteBufCodecs.stringUtf8(MESSAGE_LIMIT),
        ConfigSnapshotPayload::unavailableReason,
        ConfigSnapshotPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
