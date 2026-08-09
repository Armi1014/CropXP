package net.laslow.cropxp.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class CropXPConfigValidator {
    private static final Pattern BLOCK_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");
    private static final Pattern PROPERTY_NAME = Pattern.compile("[a-z0-9_]+");

    private CropXPConfigValidator() {
    }

    public static List<String> validate(CropXPConfig config) {
        List<String> errors = new ArrayList<>();
        if (config.schemaVersion != 1) {
            errors.add("schemaVersion must be 1.");
        }
        if (config.xp == null) {
            errors.add("xp must be an object with min and max values.");
        } else {
            validateXp("xp", config.xp.min, config.xp.max, errors);
        }
        validateChance("chance", config.chance, errors);
        if (config.crops == null) {
            errors.add("crops must be a JSON object.");
            return List.copyOf(errors);
        }

        for (Map.Entry<String, CropXPConfig.CropOverride> entry : config.crops.entrySet()) {
            String blockId = entry.getKey();
            CropXPConfig.CropOverride override = entry.getValue();
            if (blockId == null || !BLOCK_ID.matcher(blockId).matches()) {
                errors.add("Invalid block ID: " + blockId);
                continue;
            }
            if (override == null) {
                errors.add("Override for " + blockId + " must be an object.");
                continue;
            }

            int inheritedMin = config.xp == null ? 1 : config.xp.min;
            int inheritedMax = config.xp == null ? 3 : config.xp.max;
            int minimum = override.xpMin == null ? inheritedMin : override.xpMin;
            int maximum = override.xpMax == null ? inheritedMax : override.xpMax;
            validateXp("crops." + blockId, minimum, maximum, errors);
            if (override.chance != null) {
                validateChance("crops." + blockId + ".chance", override.chance, errors);
            }
            if (override.matureState != null) {
                for (Map.Entry<String, String> property : override.matureState.entrySet()) {
                    if (property.getKey() == null || !PROPERTY_NAME.matcher(property.getKey()).matches()) {
                        errors.add("Invalid state property name for " + blockId + ": " + property.getKey());
                    }
                    if (property.getValue() == null || property.getValue().isBlank()) {
                        errors.add("State property " + property.getKey() + " for " + blockId + " needs a value.");
                    }
                }
            }
        }
        return List.copyOf(errors);
    }

    private static void validateXp(String location, int minimum, int maximum, List<String> errors) {
        if (minimum < 1 || minimum > 1_000) {
            errors.add(location + " minimum XP must be between 1 and 1000.");
        }
        if (maximum < 1 || maximum > 1_000) {
            errors.add(location + " maximum XP must be between 1 and 1000.");
        }
        if (minimum > maximum) {
            errors.add(location + " minimum XP cannot exceed maximum XP.");
        }
    }

    private static void validateChance(String location, double chance, List<String> errors) {
        if (!Double.isFinite(chance) || chance < 0.0D || chance > 1.0D) {
            errors.add(location + " must be between 0 and 1.");
        }
    }
}
