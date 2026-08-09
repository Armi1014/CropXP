package net.laslow.cropxp.config;

import java.util.LinkedHashMap;
import java.util.Map;

public final class CropXPConfig {
    public int schemaVersion = 1;
    public boolean enabled = true;
    public XpRange xp = new XpRange();
    public double chance = 1.0D;
    public boolean allowCreative = false;
    public boolean awardOnBreak = true;
    public boolean awardOnRightClick = true;
    public boolean automaticCropBlockDetection = true;
    public Map<String, CropOverride> crops = new LinkedHashMap<>();

    public EffectiveCropSettings settingsFor(String blockId) {
        CropOverride override = crops == null ? null : crops.get(blockId);
        int minimum = override != null && override.xpMin != null ? override.xpMin : xp.min;
        int maximum = override != null && override.xpMax != null ? override.xpMax : xp.max;
        double effectiveChance = override != null && override.chance != null ? override.chance : chance;
        boolean effectiveEnabled = override == null || override.enabled == null || override.enabled;
        return new EffectiveCropSettings(effectiveEnabled, minimum, maximum, effectiveChance);
    }

    public static final class XpRange {
        public int min = 1;
        public int max = 3;

        public XpRange() {
        }

        public XpRange(int min, int max) {
            this.min = min;
            this.max = max;
        }
    }

    public static final class CropOverride {
        public Boolean enabled;
        public Integer xpMin;
        public Integer xpMax;
        public Double chance;
        public Map<String, String> matureState = new LinkedHashMap<>();
    }

    public record EffectiveCropSettings(boolean enabled, int xpMin, int xpMax, double chance) {
    }
}
