package net.laslow.cropxp.neoforge;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class NeoForgePermission {
    private NeoForgePermission() {
    }

    public static boolean canEdit(ServerPlayer player) {
        return !player.level().getServer().isDedicatedServer()
            && Commands.LEVEL_OWNERS.check(player.permissions());
    }

    static boolean canManage(CommandSourceStack source) {
        return Commands.LEVEL_OWNERS.check(source.permissions());
    }
}
