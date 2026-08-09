package net.laslow.cropxp;

import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;

final class FabricPermissions {
    private FabricPermissions() {
    }

    static boolean canEdit(ServerPlayerEntity player) {
        return !player.getEntityWorld().getServer().isDedicated()
            && CommandManager.OWNERS_CHECK.allows(player.getPermissions());
    }
}
