package net.laslow.cropxp;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.laslow.cropxp.client.FabricConfigScreenController;
import net.minecraft.network.PacketByteBuf;

public final class FabricCropXPClientNetworking {
    private FabricCropXPClientNetworking() {
    }

    public static void registerClient() {
        ClientPlayNetworking.registerGlobalReceiver(FabricCropXPNetworking.SNAPSHOT, (client, handler, buffer, responseSender) -> {
            String json = buffer.readString(CropXPCommon.MAX_CONFIG_BYTES);
            long revision = buffer.readVarLong();
            boolean canEdit = buffer.readBoolean();
            String warnings = buffer.readString(CropXPCommon.MAX_CONFIG_BYTES);
            String unavailable = readNullableString(buffer);
            client.execute(() -> FabricConfigScreenController.openSnapshot(json, revision, canEdit, warnings, unavailable));
        });
        ClientPlayNetworking.registerGlobalReceiver(FabricCropXPNetworking.RESULT, (client, handler, buffer, responseSender) -> {
            boolean success = buffer.readBoolean();
            buffer.readVarLong();
            String message = buffer.readString(CropXPCommon.MAX_CONFIG_BYTES);
            client.execute(() -> FabricConfigScreenController.handleSaveResult(success, message));
        });
    }

    public static boolean requestSnapshot() {
        if (!ClientPlayNetworking.canSend(FabricCropXPNetworking.REQUEST)) {
            return false;
        }
        ClientPlayNetworking.send(FabricCropXPNetworking.REQUEST, PacketByteBufs.empty());
        return true;
    }

    public static void sendUpdate(long revision, String json) {
        if (!ClientPlayNetworking.canSend(FabricCropXPNetworking.UPDATE)) {
            FabricConfigScreenController.handleSaveResult(false, "The server does not accept CropXP configuration updates.");
            return;
        }
        PacketByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarLong(revision);
        buffer.writeString(json, CropXPCommon.MAX_CONFIG_BYTES);
        ClientPlayNetworking.send(FabricCropXPNetworking.UPDATE, buffer);
    }

    private static String readNullableString(PacketByteBuf buffer) {
        return buffer.readBoolean() ? buffer.readString(CropXPCommon.MAX_CONFIG_BYTES) : null;
    }
}
