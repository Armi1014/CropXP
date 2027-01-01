package net.laslow.cropxp;

import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

final class FabricPermissions {
    private FabricPermissions() {
    }

    static boolean canEdit(ServerPlayerEntity player) {
        return !player.getServer().isDedicated()
            && player.getCommandSource().hasPermissionLevel(4);
    }

    static boolean canManage(ServerCommandSource source) {
        return source.hasPermissionLevel(4);
    }
}
