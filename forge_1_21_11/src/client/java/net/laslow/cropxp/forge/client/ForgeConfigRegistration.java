package net.laslow.cropxp.forge.client;

import net.laslow.cropxp.CropXPCommon;
import net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory;
import net.minecraftforge.fml.ModList;

final class ForgeConfigRegistration {
    private ForgeConfigRegistration() {}

    static void register(ForgeCropXPClient client) {
        ModList.get().getModContainerById(CropXPCommon.MOD_ID).orElseThrow().registerExtensionPoint(
            ConfigScreenFactory.class, () -> new ConfigScreenFactory(client::createScreen));
    }
}
