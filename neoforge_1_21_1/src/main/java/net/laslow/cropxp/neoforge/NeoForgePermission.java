package net.laslow.cropxp.neoforge;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

public final class NeoForgePermission {
    private NeoForgePermission() {
    }

    public static boolean canEdit(ServerPlayer player) {
        return !player.getServer().isDedicatedServer()
            && player.createCommandSourceStack().hasPermission(4);
    }

    static boolean canManage(CommandSourceStack source) {
        return source.hasPermission(4);
    }
}
