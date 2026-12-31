package net.laslow.cropxp.forge;

import java.util.Map;
import net.laslow.cropxp.config.CropXPConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.core.BlockPos;

public final class ForgeCropSupport {
    private ForgeCropSupport() {
    }

    public static String blockId(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
    }

    public static boolean isMature(BlockState state, CropXPConfig config) {
        String blockId = blockId(state);
        CropXPConfig.CropOverride override = config.crops == null ? null : config.crops.get(blockId);
        if (override != null && override.matureState != null && !override.matureState.isEmpty()) {
            return matchesMatureState(state, override.matureState);
        }

        if (state.getBlock() instanceof CropBlock cropBlock) {
            return (config.automaticCropBlockDetection || override != null) && cropBlock.isMaxAge(state);
        }
        if (state.getBlock() instanceof NetherWartBlock) {
            return state.getValue(NetherWartBlock.AGE) >= 3;
        }
        if (state.getBlock() instanceof CocoaBlock) {
            return state.getValue(CocoaBlock.AGE) >= 2;
        }
        if (state.getBlock() instanceof SweetBerryBushBlock) {
            // Vanilla permits harvesting at ages 2 and 3.
            return state.getValue(SweetBerryBushBlock.AGE) >= 2;
        }
        if (state.getBlock() instanceof PitcherCropBlock) {
            return state.getValue(PitcherCropBlock.AGE) >= PitcherCropBlock.MAX_AGE;
        }
        if (state.getBlock() instanceof StemBlock) {
            return state.getValue(StemBlock.AGE) >= StemBlock.MAX_AGE;
        }
        return CaveVines.hasGlowBerries(state);
    }

    public static boolean isKnownCrop(BlockState state) {
        return state.getBlock() instanceof CropBlock
            || state.getBlock() instanceof NetherWartBlock
            || state.getBlock() instanceof CocoaBlock
            || state.getBlock() instanceof SweetBerryBushBlock
            || state.getBlock() instanceof StemBlock
            || state.getBlock() instanceof PitcherCropBlock
            || state.hasProperty(CaveVines.BERRIES);
    }

    public static BlockPos canonicalPosition(BlockState state, BlockPos position) {
        if (state.getBlock() instanceof PitcherCropBlock
            && state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
            && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return position.below();
        }
        return position;
    }

    public static boolean matchesMatureState(BlockState state, Map<String, String> expectedProperties) {
        for (Map.Entry<String, String> entry : expectedProperties.entrySet()) {
            Property<?> property = state.getBlock().getStateDefinition().getProperty(entry.getKey());
            if (property == null || !propertyValueName(state, property).equals(entry.getValue())) {
                return false;
            }
        }
        return true;
    }

    public static boolean propertyAllowsValue(Property<?> property, String expectedValue) {
        return property.getPossibleValues().stream()
            .anyMatch(value -> propertyValueName(property, value).equals(expectedValue));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static String propertyValueName(BlockState state, Property<?> property) {
        Property rawProperty = property;
        Comparable value = state.getValue(rawProperty);
        return rawProperty.getName(value);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static String propertyValueName(Property<?> property, Comparable<?> value) {
        return ((Property) property).getName((Comparable) value);
    }

    public static BlockState defaultState(String blockId) {
        ResourceLocation id = ResourceLocation.tryParse(blockId);
        if (id == null) {
            return null;
        }
        return BuiltInRegistries.BLOCK.getOptional(id).map(block -> block.defaultBlockState()).orElse(null);
    }
}
