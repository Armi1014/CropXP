package net.laslow.cropxp;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

final class FabricPermissions {
    private FabricPermissions() {
    }

    static boolean canEdit(ServerPlayer player) {
        return !player.level().getServer().isDedicatedServer()
            && player.permissions().hasPermission(Permissions.COMMANDS_OWNER);
    }
}
