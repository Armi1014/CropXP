package net.laslow.cropxp;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class FabricCropXPNetworking {
    private FabricCropXPNetworking() {
    }

    public static void registerServer() {
        PayloadTypeRegistry.serverboundPlay().register(RequestPayload.ID, RequestPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(UpdatePayload.ID, UpdatePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SnapshotPayload.ID, SnapshotPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ResultPayload.ID, ResultPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RequestPayload.ID, (payload, context) -> sendSnapshot(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(UpdatePayload.ID, (payload, context) ->
            handleUpdate(context.player(), payload.revision(), payload.json())
        );
    }

    public static boolean sendSnapshot(ServerPlayer player) {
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

    private static void handleUpdate(ServerPlayer player, long revision, String json) {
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

    public record RequestPayload() implements CustomPacketPayload {
        public static final RequestPayload INSTANCE = new RequestPayload();
        public static final Type<RequestPayload> ID = payloadId("config_request");
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestPayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> { },
            buffer -> INSTANCE
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record SnapshotPayload(
        String json,
        long revision,
        boolean canEdit,
        String warnings,
        String unavailableReason
    ) implements CustomPacketPayload {
        public static final Type<SnapshotPayload> ID = payloadId("config_snapshot");
        public static final StreamCodec<RegistryFriendlyByteBuf, SnapshotPayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> {
                buffer.writeUtf(payload.json(), CropXPCommon.MAX_CONFIG_BYTES);
                buffer.writeVarLong(payload.revision());
                buffer.writeBoolean(payload.canEdit());
                buffer.writeUtf(payload.warnings(), CropXPCommon.MAX_CONFIG_BYTES);
                writeNullable(buffer, payload.unavailableReason());
            },
            buffer -> new SnapshotPayload(
                buffer.readUtf(CropXPCommon.MAX_CONFIG_BYTES),
                buffer.readVarLong(),
                buffer.readBoolean(),
                buffer.readUtf(CropXPCommon.MAX_CONFIG_BYTES),
                readNullable(buffer)
            )
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record UpdatePayload(long revision, String json) implements CustomPacketPayload {
        public static final Type<UpdatePayload> ID = payloadId("config_update");
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdatePayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> {
                buffer.writeVarLong(payload.revision());
                buffer.writeUtf(payload.json(), CropXPCommon.MAX_CONFIG_BYTES);
            },
            buffer -> new UpdatePayload(buffer.readVarLong(), buffer.readUtf(CropXPCommon.MAX_CONFIG_BYTES))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record ResultPayload(boolean success, long revision, String message) implements CustomPacketPayload {
        public static final Type<ResultPayload> ID = payloadId("config_result");
        public static final StreamCodec<RegistryFriendlyByteBuf, ResultPayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> {
                buffer.writeBoolean(payload.success());
                buffer.writeVarLong(payload.revision());
                buffer.writeUtf(payload.message(), CropXPCommon.MAX_CONFIG_BYTES);
            },
            buffer -> new ResultPayload(buffer.readBoolean(), buffer.readVarLong(), buffer.readUtf(CropXPCommon.MAX_CONFIG_BYTES))
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    private static void writeNullable(RegistryFriendlyByteBuf buffer, String value) {
        buffer.writeBoolean(value != null);
        if (value != null) {
            buffer.writeUtf(value, CropXPCommon.MAX_CONFIG_BYTES);
        }
    }

    private static String readNullable(RegistryFriendlyByteBuf buffer) {
        return buffer.readBoolean() ? buffer.readUtf(CropXPCommon.MAX_CONFIG_BYTES) : null;
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadId(String path) {
        return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(CropXPCommon.MOD_ID, path));
    }
}
