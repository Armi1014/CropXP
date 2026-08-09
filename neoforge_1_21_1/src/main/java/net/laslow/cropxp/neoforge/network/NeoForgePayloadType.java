package net.laslow.cropxp.neoforge.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public final class NeoForgePayloadType {
    private NeoForgePayloadType() {
    }

    public static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> create(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            throw new IllegalArgumentException("Invalid payload ID: " + id);
        }
        return new CustomPacketPayload.Type<>(location);
    }
}
