package net.laslow.cropxp.forge;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.CropXPServices;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.laslow.cropxp.network.CropXPProtocol;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public final class ForgeCropXPNetwork {
    private static final int MAX_MESSAGE_CHARACTERS = 4_096;
    private static final int MAX_WARNINGS = 64;
    private static final SimpleChannel CHANNEL = ChannelBuilder
        .named(Identifier.fromNamespaceAndPath(CropXPCommon.MOD_ID, "main"))
        .networkProtocolVersion(Integer.parseInt(CropXPProtocol.VERSION))
        .optional()
        .simpleChannel();
    private static final ClientReceiver NOOP_RECEIVER = new ClientReceiver() {
        @Override
        public void receiveSnapshot(SnapshotPacket packet) {
        }

        @Override
        public void receiveResult(ResultPacket packet) {
        }
    };

    private static volatile ClientReceiver clientReceiver = NOOP_RECEIVER;
    private static boolean initialized;

    private ForgeCropXPNetwork() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        int packetId = 0;
        CHANNEL.messageBuilder(RequestPacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
            .encoder((packet, buffer) -> { })
            .decoder(buffer -> new RequestPacket())
            .consumerMainThread(ForgeCropXPNetwork::handleRequest)
            .add();
        CHANNEL.messageBuilder(SnapshotPacket.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(SnapshotPacket::encode)
            .decoder(SnapshotPacket::decode)
            .consumerMainThread((packet, context) -> {
                clientReceiver.receiveSnapshot(packet);
                context.setPacketHandled(true);
            })
            .add();
        CHANNEL.messageBuilder(UpdatePacket.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(UpdatePacket::encode)
            .decoder(UpdatePacket::decode)
            .consumerMainThread(ForgeCropXPNetwork::handleUpdate)
            .add();
        CHANNEL.messageBuilder(ResultPacket.class, packetId, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(ResultPacket::encode)
            .decoder(ResultPacket::decode)
            .consumerMainThread((packet, context) -> {
                clientReceiver.receiveResult(packet);
                context.setPacketHandled(true);
            })
            .add();
    }

    public static boolean canSend(Connection connection) {
        return CHANNEL.isRemotePresent(connection);
    }

    public static void sendToServer(Object packet) {
        CHANNEL.send(packet, PacketDistributor.SERVER.noArg());
    }

    public static void setClientReceiver(ClientReceiver receiver) {
        clientReceiver = Objects.requireNonNull(receiver, "receiver");
    }

    public static boolean canSendTo(ServerPlayer player) {
        return canSend(player.connection.getConnection());
    }

    public static void sendSnapshot(ServerPlayer player) {
        if (!canSendTo(player)) {
            return;
        }
        CropXPConfigManager.Snapshot snapshot = CropXPServices.config().snapshot(canEdit(player));
        sendTo(player, new SnapshotPacket(
            snapshot.json(),
            snapshot.revision(),
            snapshot.canEdit(),
            snapshot.warnings(),
            snapshot.unavailableReason()
        ));
    }

    private static void handleRequest(RequestPacket packet, CustomPayloadEvent.Context context) {
        ServerPlayer sender = context.getSender();
        if (sender != null) {
            sendSnapshot(sender);
        }
        context.setPacketHandled(true);
    }

    private static void handleUpdate(UpdatePacket packet, CustomPayloadEvent.Context context) {
        ServerPlayer sender = context.getSender();
        if (sender == null) {
            context.setPacketHandled(true);
            return;
        }

        CropXPConfigManager manager = CropXPServices.config();
        CropXPConfigManager.UpdateResult result;
        if (!canEdit(sender)) {
            result = CropXPConfigManager.UpdateResult.failure(
                manager.snapshot(false).revision(),
                "Dedicated-server settings must be edited in config/cropxp.json on the server."
            );
        } else {
            result = manager.applyUpdate(packet.revision(), packet.json());
        }
        if (canSendTo(sender)) {
            sendTo(sender, new ResultPacket(
                result.success(),
                result.revision(),
                result.json(),
                result.message(),
                result.warnings()
            ));
        }
        context.setPacketHandled(true);
    }

    private static void sendTo(ServerPlayer player, Object packet) {
        CHANNEL.send(packet, PacketDistributor.PLAYER.with(player));
    }

    private static boolean canEdit(ServerPlayer player) {
        return !player.level().getServer().isDedicatedServer()
            && player.permissions().hasPermission(Permissions.COMMANDS_OWNER);
    }

    private static void writeWarnings(FriendlyByteBuf buffer, List<String> warnings) {
        int count = Math.min(warnings.size(), MAX_WARNINGS);
        buffer.writeVarInt(count);
        for (int index = 0; index < count; index++) {
            buffer.writeUtf(truncate(warnings.get(index), MAX_MESSAGE_CHARACTERS), MAX_MESSAGE_CHARACTERS);
        }
    }

    private static List<String> readWarnings(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_WARNINGS) {
            throw new IllegalArgumentException("Invalid CropXP warning count: " + count);
        }
        List<String> warnings = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            warnings.add(buffer.readUtf(MAX_MESSAGE_CHARACTERS));
        }
        return List.copyOf(warnings);
    }

    private static void writeNullable(FriendlyByteBuf buffer, String value, int maximumCharacters) {
        buffer.writeBoolean(value != null);
        if (value != null) {
            buffer.writeUtf(truncate(value, maximumCharacters), maximumCharacters);
        }
    }

    private static String readNullable(FriendlyByteBuf buffer, int maximumCharacters) {
        return buffer.readBoolean() ? buffer.readUtf(maximumCharacters) : null;
    }

    private static String truncate(String value, int maximumCharacters) {
        return value.length() <= maximumCharacters ? value : value.substring(0, maximumCharacters);
    }

    public interface ClientReceiver {
        void receiveSnapshot(SnapshotPacket packet);

        void receiveResult(ResultPacket packet);
    }

    public record RequestPacket() {
    }

    public record SnapshotPacket(
        String json,
        long revision,
        boolean canEdit,
        List<String> warnings,
        String unavailableReason
    ) {
        public SnapshotPacket {
            warnings = List.copyOf(warnings);
        }

        private static void encode(SnapshotPacket packet, FriendlyByteBuf buffer) {
            buffer.writeUtf(packet.json, CropXPCommon.MAX_CONFIG_BYTES);
            buffer.writeVarLong(packet.revision);
            buffer.writeBoolean(packet.canEdit);
            writeWarnings(buffer, packet.warnings);
            writeNullable(buffer, packet.unavailableReason, MAX_MESSAGE_CHARACTERS);
        }

        private static SnapshotPacket decode(FriendlyByteBuf buffer) {
            String json = buffer.readUtf(CropXPCommon.MAX_CONFIG_BYTES);
            long revision = buffer.readVarLong();
            boolean canEdit = buffer.readBoolean();
            List<String> warnings = readWarnings(buffer);
            String unavailableReason = readNullable(buffer, MAX_MESSAGE_CHARACTERS);
            return new SnapshotPacket(json, revision, canEdit, warnings, unavailableReason);
        }
    }

    public record UpdatePacket(long revision, String json) {
        private static void encode(UpdatePacket packet, FriendlyByteBuf buffer) {
            buffer.writeVarLong(packet.revision);
            buffer.writeUtf(packet.json, CropXPCommon.MAX_CONFIG_BYTES);
        }

        private static UpdatePacket decode(FriendlyByteBuf buffer) {
            return new UpdatePacket(buffer.readVarLong(), buffer.readUtf(CropXPCommon.MAX_CONFIG_BYTES));
        }
    }

    public record ResultPacket(boolean success, long revision, String json, String message, List<String> warnings) {
        public ResultPacket {
            warnings = List.copyOf(warnings);
        }

        private static void encode(ResultPacket packet, FriendlyByteBuf buffer) {
            buffer.writeBoolean(packet.success);
            buffer.writeVarLong(packet.revision);
            writeNullable(buffer, packet.json, CropXPCommon.MAX_CONFIG_BYTES);
            buffer.writeUtf(truncate(packet.message, MAX_MESSAGE_CHARACTERS), MAX_MESSAGE_CHARACTERS);
            writeWarnings(buffer, packet.warnings);
        }

        private static ResultPacket decode(FriendlyByteBuf buffer) {
            boolean success = buffer.readBoolean();
            long revision = buffer.readVarLong();
            String json = readNullable(buffer, CropXPCommon.MAX_CONFIG_BYTES);
            String message = buffer.readUtf(MAX_MESSAGE_CHARACTERS);
            List<String> warnings = readWarnings(buffer);
            return new ResultPacket(success, revision, json, message, warnings);
        }
    }
}
