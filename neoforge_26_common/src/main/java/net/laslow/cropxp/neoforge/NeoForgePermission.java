package net.laslow.cropxp.neoforge;

import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.level.ServerPlayer;

public final class NeoForgePermission {
    private NeoForgePermission() {
    }

    public static boolean canEdit(ServerPlayer player) {
        return !player.level().getServer().isDedicatedServer()
            && player.permissions().hasPermission(Permissions.COMMANDS_OWNER);
    }
}
