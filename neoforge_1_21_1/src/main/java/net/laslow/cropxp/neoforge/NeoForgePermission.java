package net.laslow.cropxp.neoforge;

import net.minecraft.server.level.ServerPlayer;

public final class NeoForgePermission {
    private NeoForgePermission() {
    }

    public static boolean canEdit(ServerPlayer player) {
        return !player.getServer().isDedicatedServer()
            && player.createCommandSourceStack().hasPermission(4);
    }
}
