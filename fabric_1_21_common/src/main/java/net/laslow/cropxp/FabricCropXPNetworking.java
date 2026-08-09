package net.laslow.cropxp;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class FabricCropXPNetworking {
    private FabricCropXPNetworking() {
    }

    public static void registerServer() {
        PayloadTypeRegistry.playC2S().register(RequestPayload.ID, RequestPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(UpdatePayload.ID, UpdatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SnapshotPayload.ID, SnapshotPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ResultPayload.ID, ResultPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RequestPayload.ID, (payload, context) -> sendSnapshot(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(UpdatePayload.ID, (payload, context) ->
            handleUpdate(context.player(), payload.revision(), payload.json())
        );
    }

    public static boolean sendSnapshot(ServerPlayerEntity player) {
        if (!ServerPlayNetworking.canSend(player, SnapshotPayload.ID)) {
            return false;
        }
        CropXPConfigManager.Snapshot snapshot = CropXPServices.config().snapshot(FabricPermissions.canEdit(player));
        ServerPlayNetworking.send(player, new SnapshotPayload(
            snapshot.json(),
            snapshot.revision(),
            snapshot.canEdit(),
            String.join("\n", snapshot.warnings()),
            snapshot.unavailableReason()
        ));
        return true;
    }

    private static void handleUpdate(ServerPlayerEntity player, long revision, String json) {
        if (!ServerPlayNetworking.canSend(player, ResultPayload.ID)) {
            return;
        }
        CropXPConfigManager.UpdateResult result;
        if (!FabricPermissions.canEdit(player)) {
            result = CropXPConfigManager.UpdateResult.failure(
                CropXPServices.config().snapshot(false).revision(),
                "Dedicated-server settings must be edited in config/cropxp.json on the server."
            );
        } else {
            result = CropXPServices.config().applyUpdate(revision, json);
        }
        ServerPlayNetworking.send(player, new ResultPayload(result.success(), result.revision(), result.message()));
    }

    public record RequestPayload() implements CustomPayload {
        public static final RequestPayload INSTANCE = new RequestPayload();
        public static final Id<RequestPayload> ID = payloadId("config_request");
        public static final PacketCodec<RegistryByteBuf, RequestPayload> CODEC = CustomPayload.codecOf(
            (payload, buffer) -> { },
            buffer -> INSTANCE
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record SnapshotPayload(
        String json,
        long revision,
        boolean canEdit,
        String warnings,
        String unavailableReason
    ) implements CustomPayload {
        public static final Id<SnapshotPayload> ID = payloadId("config_snapshot");
        public static final PacketCodec<RegistryByteBuf, SnapshotPayload> CODEC = CustomPayload.codecOf(
            (payload, buffer) -> {
                buffer.writeString(payload.json(), CropXPCommon.MAX_CONFIG_BYTES);
                buffer.writeVarLong(payload.revision());
                buffer.writeBoolean(payload.canEdit());
                buffer.writeString(payload.warnings(), CropXPCommon.MAX_CONFIG_BYTES);
                writeNullable(buffer, payload.unavailableReason());
            },
            buffer -> new SnapshotPayload(
                buffer.readString(CropXPCommon.MAX_CONFIG_BYTES),
                buffer.readVarLong(),
                buffer.readBoolean(),
                buffer.readString(CropXPCommon.MAX_CONFIG_BYTES),
                readNullable(buffer)
            )
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record UpdatePayload(long revision, String json) implements CustomPayload {
        public static final Id<UpdatePayload> ID = payloadId("config_update");
        public static final PacketCodec<RegistryByteBuf, UpdatePayload> CODEC = CustomPayload.codecOf(
            (payload, buffer) -> {
                buffer.writeVarLong(payload.revision());
                buffer.writeString(payload.json(), CropXPCommon.MAX_CONFIG_BYTES);
            },
            buffer -> new UpdatePayload(buffer.readVarLong(), buffer.readString(CropXPCommon.MAX_CONFIG_BYTES))
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record ResultPayload(boolean success, long revision, String message) implements CustomPayload {
        public static final Id<ResultPayload> ID = payloadId("config_result");
        public static final PacketCodec<RegistryByteBuf, ResultPayload> CODEC = CustomPayload.codecOf(
            (payload, buffer) -> {
                buffer.writeBoolean(payload.success());
                buffer.writeVarLong(payload.revision());
                buffer.writeString(payload.message(), CropXPCommon.MAX_CONFIG_BYTES);
            },
            buffer -> new ResultPayload(buffer.readBoolean(), buffer.readVarLong(), buffer.readString(CropXPCommon.MAX_CONFIG_BYTES))
        );

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    private static void writeNullable(RegistryByteBuf buffer, String value) {
        buffer.writeBoolean(value != null);
        if (value != null) {
            buffer.writeString(value, CropXPCommon.MAX_CONFIG_BYTES);
        }
    }

    private static String readNullable(RegistryByteBuf buffer) {
        return buffer.readBoolean() ? buffer.readString(CropXPCommon.MAX_CONFIG_BYTES) : null;
    }

    private static <T extends CustomPayload> CustomPayload.Id<T> payloadId(String path) {
        return new CustomPayload.Id<>(Identifier.of(CropXPCommon.MOD_ID, path));
    }
}
