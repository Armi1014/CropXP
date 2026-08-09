package net.laslow.cropxp;

import com.mojang.logging.LogUtils;
import net.laslow.cropxp.forge.ForgeCropConfigEnvironment;
import net.laslow.cropxp.forge.ForgeCropXPEvents;
import net.laslow.cropxp.forge.ForgeCropXPNetwork;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

@Mod(CropXPCommon.MOD_ID)
public final class CropXP {
    private static final Logger LOGGER = LogUtils.getLogger();

    public CropXP() {
        ForgeCropXPNetwork.initialize();
        ForgeCropXPEvents.register();
    }

    public static void initializeServerConfig() {
        CropXPServices.initialize(FMLPaths.CONFIGDIR.get(), new ForgeCropConfigEnvironment(), LOGGER::warn);
    }
}
