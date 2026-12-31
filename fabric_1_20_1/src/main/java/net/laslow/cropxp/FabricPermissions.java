package net.laslow.cropxp;

import net.minecraft.server.command.ServerCommandSource;

final class FabricPermissions {
    private FabricPermissions() {}

    static boolean canManage(ServerCommandSource source) {
        return source.hasPermissionLevel(4);
    }
}
