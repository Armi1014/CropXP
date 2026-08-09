package net.laslow.cropxp;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import net.laslow.cropxp.config.CropXPConfig;

public final class CropXPCommon {
    public static final String MOD_ID = "cropxp";
    public static final String CONFIG_FILE_NAME = "cropxp.json";
    public static final int MAX_CONFIG_BYTES = 65_536;

    private CropXPCommon() {
    }

    public static boolean shouldAwardCropXp(
        CropXPConfig config,
        CropXPConfig.EffectiveCropSettings settings,
        boolean creative,
        boolean spectator,
        boolean matureCrop,
        boolean rightClick,
        double chanceRoll
    ) {
        return isEligible(config, settings, creative, spectator, matureCrop, rightClick)
            && passesChance(settings.chance(), chanceRoll);
    }

    public static boolean isEligible(
        CropXPConfig config,
        CropXPConfig.EffectiveCropSettings settings,
        boolean creative,
        boolean spectator,
        boolean matureCrop,
        boolean rightClick
    ) {
        if (!config.enabled || !settings.enabled() || !matureCrop || spectator) {
            return false;
        }
        if (creative && !config.allowCreative) {
            return false;
        }
        return rightClick ? config.awardOnRightClick : config.awardOnBreak;
    }

    public static boolean passesChance(double chance, double roll) {
        return chance >= 1.0D || chance > 0.0D && roll >= 0.0D && roll < chance;
    }

    public static boolean rollChance(double chance, DoubleSupplier randomRoll) {
        if (chance <= 0.0D) {
            return false;
        }
        return chance >= 1.0D || passesChance(chance, randomRoll.getAsDouble());
    }

    public static int randomCropXp(CropXPConfig.EffectiveCropSettings settings) {
        return ThreadLocalRandom.current().nextInt(settings.xpMin(), settings.xpMax() + 1);
    }

    public static int xpFromRoll(int minimum, int maximum, int roll) {
        return minimum + Math.floorMod(roll, maximum - minimum + 1);
    }
}
