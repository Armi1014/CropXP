package net.laslow.cropxp.neoforge;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.laslow.cropxp.AdminCommands;
import net.laslow.cropxp.CropXPServices;
import net.laslow.cropxp.config.CropXPConfigManager;
import net.laslow.cropxp.gameplay.HarvestStats;
import net.laslow.cropxp.neoforge.network.ConfigSnapshotPayload;
import net.laslow.cropxp.neoforge.network.NeoForgePayloads;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NeoForgeCommands {
    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
            AdminCommands.attach(Commands.literal("cropxp"),
            Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_OWNER)),
                (source, message) -> source.sendSuccess(() -> Component.literal(message), false),
                (source, message) -> source.sendFailure(Component.literal(message)))
                .then(Commands.literal("stats").executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    var panel = Component.empty();
                    HarvestStats.render(player.getUUID(), (color, part) ->
                        panel.append(Component.literal(part).withStyle(net.minecraft.ChatFormatting.valueOf(color.name()))));
                    player.sendSystemMessage(panel);
                    return 1;
                }))
                .then(Commands.literal("config").executes(context -> openConfig(context.getSource())))
        );
    }

    private static int openConfig(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!player.connection.hasChannel(ConfigSnapshotPayload.TYPE)) {
            source.sendFailure(Component.literal(
                "Install CropXP on the client to open the configuration screen. Server gameplay remains active."
            ));
            return 0;
        }

        CropXPConfigManager.Snapshot snapshot = CropXPServices.config().snapshot(NeoForgePermission.canEdit(player));
        PacketDistributor.sendToPlayer(player, NeoForgePayloads.snapshotPayload(snapshot));
        return Command.SINGLE_SUCCESS;
    }
}
