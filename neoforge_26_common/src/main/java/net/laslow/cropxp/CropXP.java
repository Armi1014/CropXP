package net.laslow.cropxp;

import net.laslow.cropxp.neoforge.NeoForgeCommands;
import net.laslow.cropxp.neoforge.NeoForgeGameplayEvents;
import net.laslow.cropxp.neoforge.NeoForgeNetworkRegistration;
import net.laslow.cropxp.neoforge.NeoForgeServerLifecycle;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(CropXPCommon.MOD_ID)
public final class CropXP {
    public CropXP(IEventBus modEventBus, ModContainer modContainer) {
        NeoForge.EVENT_BUS.register(new NeoForgeServerLifecycle());
        NeoForge.EVENT_BUS.register(new NeoForgeGameplayEvents());
        NeoForge.EVENT_BUS.register(new NeoForgeCommands());
        NeoForgeNetworkRegistration.register(modEventBus);
    }
}
