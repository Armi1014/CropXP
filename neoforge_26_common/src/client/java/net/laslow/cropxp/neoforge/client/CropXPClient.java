package net.laslow.cropxp.neoforge.client;

import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.neoforge.client.gui.CropXPConfigScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = CropXPCommon.MOD_ID, dist = Dist.CLIENT)
public final class CropXPClient {
    public CropXPClient(IEventBus modEventBus, ModContainer container) {
        container.registerExtensionPoint(
            IConfigScreenFactory.class,
            (ignoredContainer, parent) -> CropXPConfigScreen.local(parent)
        );
        NeoForgeClientTransport.register(modEventBus);
    }
}
