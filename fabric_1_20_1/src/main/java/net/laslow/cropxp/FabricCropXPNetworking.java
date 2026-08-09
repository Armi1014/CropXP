package net.laslow.cropxp;

import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class FabricCropXPNetworking {
    static final Identifier REQUEST = new Identifier(CropXPCommon.MOD_ID, "config_request");
    static final Identifier SNAPSHOT = new Identifier(CropXPCommon.MOD_ID, "config_snapshot");
    static final Identifier UPDATE = new Identifier(CropXPCommon.MOD_ID, "config_update");
    static final Identifier RESULT = new Identifier(CropXPCommon.MOD_ID, "config_result");

    private FabricCropXPNetworking() {
    }

    public static void registerServer() {
        ServerPlayNetworking.registerGlobalReceiver(REQUEST, (server, player, handler, buffer, responseSender) ->
            server.execute(() -> sendSnapshot(player))
        );
        ServerPlayNetworking.registerGlobalReceiver(UPDATE, (server, player, handler, buffer, responseSender) -> {
            long revision = buffer.readVarLong();
            String json = buffer.readString(CropXPCommon.MAX_CONFIG_BYTES);
            server.execute(() -> handleUpdate(player, revision, json));
        });
    }

    public static boolean sendSnapshot(ServerPlayerEntity player) {
        if (!ServerPlayNetworking.canSend(player, SNAPSHOT)) {
            return false;
        }
        boolean canEdit = !player.getServer().isDedicated()
            && player.getCommandSource().hasPermissionLevel(4);
        CropXPConfigManager.Snapshot snapshot = CropXPServices.config().snapshot(canEdit);
        PacketByteBuf buffer = PacketByteBufs.create();
        buffer.writeString(snapshot.json(), CropXPCommon.MAX_CONFIG_BYTES);
        buffer.writeVarLong(snapshot.revision());
        buffer.writeBoolean(snapshot.canEdit());
        buffer.writeString(String.join("\n", snapshot.warnings()), CropXPCommon.MAX_CONFIG_BYTES);
        writeNullableString(buffer, snapshot.unavailableReason());
        ServerPlayNetworking.send(player, SNAPSHOT, buffer);
        return true;
    }

    private static void handleUpdate(ServerPlayerEntity player, long revision, String json) {
        if (!ServerPlayNetworking.canSend(player, RESULT)) {
            return;
        }
        CropXPConfigManager.UpdateResult result;
        if (player.getServer().isDedicated() || !player.getCommandSource().hasPermissionLevel(4)) {
            result = CropXPConfigManager.UpdateResult.failure(
                CropXPServices.config().snapshot(false).revision(),
                "Dedicated-server settings must be edited in config/cropxp.json on the server."
            );
        } else {
            result = CropXPServices.config().applyUpdate(revision, json);
        }
        PacketByteBuf buffer = PacketByteBufs.create();
        buffer.writeBoolean(result.success());
        buffer.writeVarLong(result.revision());
        buffer.writeString(result.message(), CropXPCommon.MAX_CONFIG_BYTES);
        ServerPlayNetworking.send(player, RESULT, buffer);
    }

    private static void writeNullableString(PacketByteBuf buffer, String value) {
        buffer.writeBoolean(value != null);
        if (value != null) {
            buffer.writeString(value, CropXPCommon.MAX_CONFIG_BYTES);
        }
    }
}
