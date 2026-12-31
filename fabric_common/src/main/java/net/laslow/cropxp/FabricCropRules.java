package net.laslow.cropxp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.laslow.cropxp.config.CropConfigEnvironment;
import net.laslow.cropxp.config.CropXPConfig;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.CropBlock;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public final class FabricCropRules {
    private static final Map<String, Map<String, String>> SPECIAL_CROPS = Map.of(
        "minecraft:nether_wart", Map.of("age", "3"),
        "minecraft:cocoa", Map.of("age", "2"),
        "minecraft:melon_stem", Map.of("age", "7"),
        "minecraft:pumpkin_stem", Map.of("age", "7"),
        "minecraft:sweet_berry_bush", Map.of("age", "2"),
        "minecraft:pitcher_crop", Map.of("age", "4"),
        "minecraft:cave_vines", Map.of("berries", "true"),
        "minecraft:cave_vines_plant", Map.of("berries", "true")
    );

    private FabricCropRules() {
    }

    public static String blockId(BlockState state) {
        return Registries.BLOCK.getId(state.getBlock()).toString();
    }

    public static boolean isMature(BlockState state, CropXPConfig config) {
        String blockId = blockId(state);
        CropXPConfig.CropOverride override = config.crops.get(blockId);
        if (override != null && override.enabled != null && !override.enabled) {
            return false;
        }
        if (override != null && override.matureState != null && !override.matureState.isEmpty()) {
            return matches(state, override.matureState);
        }
        if ("minecraft:sweet_berry_bush".equals(blockId)) {
            String age = propertyValue(state, "age");
            return age != null && Integer.parseInt(age) >= 2;
        }
        Map<String, String> specialState = SPECIAL_CROPS.get(blockId);
        if (specialState != null) {
            return matches(state, specialState);
        }
        if (state.getBlock() instanceof CropBlock cropBlock && (config.automaticCropBlockDetection || override != null)) {
            return cropBlock.isMature(state);
        }
        return false;
    }

    public static BlockPos canonicalPos(BlockState state, BlockPos pos) {
        if ("minecraft:pitcher_crop".equals(blockId(state)) && "upper".equals(propertyValue(state, "half"))) {
            return pos.down();
        }
        return pos;
    }

    public static CropConfigEnvironment.Inspection inspect(CropXPConfig config) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (Map.Entry<String, CropXPConfig.CropOverride> entry : config.crops.entrySet()) {
            Identifier id = Identifier.tryParse(entry.getKey());
            if (id == null || !Registries.BLOCK.containsId(id)) {
                warnings.add(entry.getKey() + " is unresolved and will remain inactive until its mod is installed.");
                continue;
            }
            Block resolved = Registries.BLOCK.get(id);
            CropXPConfig.CropOverride override = entry.getValue();
            Map<String, String> matureState = override.matureState;
            if (matureState != null && !matureState.isEmpty()) {
                validateState(entry.getKey(), resolved.getDefaultState(), matureState, errors);
            } else if (!(resolved instanceof CropBlock) && !SPECIAL_CROPS.containsKey(entry.getKey())) {
                warnings.add(entry.getKey() + " has no matureState and is not an automatically recognized crop, so it is inactive.");
            }
        }
        return new CropConfigEnvironment.Inspection(errors, warnings);
    }

    private static void validateState(String blockId, BlockState state, Map<String, String> expected, List<String> errors) {
        for (Map.Entry<String, String> entry : expected.entrySet()) {
            Property<?> property = findProperty(state, entry.getKey());
            if (property == null) {
                errors.add(blockId + " has no state property named " + entry.getKey() + ".");
            } else if (property.parse(entry.getValue()).isEmpty()) {
                errors.add(entry.getValue() + " is not a valid value for " + blockId + "." + entry.getKey() + ".");
            }
        }
    }

    private static boolean matches(BlockState state, Map<String, String> expected) {
        for (Map.Entry<String, String> entry : expected.entrySet()) {
            if (!entry.getValue().equals(propertyValue(state, entry.getKey()))) {
                return false;
            }
        }
        return true;
    }

    private static String propertyValue(BlockState state, String name) {
        Property<?> property = findProperty(state, name);
        return property == null ? null : valueName(state, property);
    }

    private static Property<?> findProperty(BlockState state, String name) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals(name)) {
                return property;
            }
        }
        return null;
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> property) {
        return property.name(state.get(property));
    }
}
