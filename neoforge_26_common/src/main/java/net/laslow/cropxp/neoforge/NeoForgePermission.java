package net.laslow.cropxp.neoforge;

import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

public final class NeoForgePermission {
    private NeoForgePermission() {
    }

    public static boolean canEdit(ServerPlayer player) {
        return !player.level().getServer().isDedicatedServer()
            && Commands.LEVEL_OWNERS.check(player.permissions());
    }
}
