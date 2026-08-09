package net.laslow.cropxp.neoforge;

import java.util.Map;
import net.laslow.cropxp.config.CropXPConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;

public final class NeoForgeCropRules {
    private NeoForgeCropRules() {
    }

    public static Evaluation evaluate(BlockState state, CropXPConfig config) {
        Block block = state.getBlock();
        String blockId = NeoForgeRegistryAdapter.blockId(block);
        CropXPConfig.CropOverride override = config.crops.get(blockId);

        boolean mature;
        if (override != null && override.matureState != null && !override.matureState.isEmpty()) {
            mature = matchesConfiguredState(state, override.matureState);
        } else if (block instanceof CropBlock cropBlock) {
            if (!config.automaticCropBlockDetection && override == null) {
                return null;
            }
            mature = cropBlock.isMaxAge(state);
        } else if (block instanceof NetherWartBlock) {
            mature = state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
        } else if (block instanceof CocoaBlock) {
            mature = state.getValue(CocoaBlock.AGE) >= CocoaBlock.MAX_AGE;
        } else if (block instanceof SweetBerryBushBlock) {
            mature = state.getValue(SweetBerryBushBlock.AGE) >= 2;
        } else if (block instanceof PitcherCropBlock) {
            mature = state.getValue(PitcherCropBlock.AGE) >= PitcherCropBlock.MAX_AGE;
        } else if (block instanceof StemBlock) {
            mature = state.getValue(StemBlock.AGE) >= StemBlock.MAX_AGE;
        } else if (state.hasProperty(CaveVines.BERRIES)) {
            mature = state.getValue(CaveVines.BERRIES);
        } else {
            return null;
        }

        return new Evaluation(blockId, config.settingsFor(blockId), mature);
    }

    public static boolean hasBuiltInMaturityRule(Block block) {
        return block instanceof CropBlock
            || block instanceof NetherWartBlock
            || block instanceof CocoaBlock
            || block instanceof SweetBerryBushBlock
            || block instanceof PitcherCropBlock
            || block instanceof StemBlock
            || block.defaultBlockState().hasProperty(CaveVines.BERRIES);
    }

    public static BlockPos canonicalPosition(BlockState state, BlockPos position) {
        if (state.getBlock() instanceof PitcherCropBlock
            && state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
            && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return position.below();
        }
        return position;
    }

    private static boolean matchesConfiguredState(BlockState state, Map<String, String> matureState) {
        for (Map.Entry<String, String> entry : matureState.entrySet()) {
            Property<?> property = state.getBlock().getStateDefinition().getProperty(entry.getKey());
            if (property == null || !state.hasProperty(property) || !stateValueName(state, property).equals(entry.getValue())) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static String stateValueName(BlockState state, Property property) {
        Comparable value = state.getValue(property);
        return property.getName(value);
    }

    public record Evaluation(
        String blockId,
        CropXPConfig.EffectiveCropSettings settings,
        boolean mature
    ) {
    }
}
