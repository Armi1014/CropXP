package net.laslow.cropxp.neoforge;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.laslow.cropxp.config.CropConfigEnvironment;
import net.laslow.cropxp.config.CropXPConfig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;

public final class NeoForgeCropConfigEnvironment implements CropConfigEnvironment {
    @Override
    public Inspection inspect(CropXPConfig config) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        for (Map.Entry<String, CropXPConfig.CropOverride> entry : config.crops.entrySet()) {
            String blockId = entry.getKey();
            CropXPConfig.CropOverride override = entry.getValue();
            Block block = NeoForgeRegistryAdapter.findBlock(blockId);
            if (block == null) {
                warnings.add("Crop override " + blockId + " is inactive because that block is not currently registered.");
                continue;
            }

            if (override.matureState != null && !override.matureState.isEmpty()) {
                for (Map.Entry<String, String> propertyEntry : override.matureState.entrySet()) {
                    Property<?> property = block.getStateDefinition().getProperty(propertyEntry.getKey());
                    if (property == null) {
                        errors.add("Block " + blockId + " has no state property named " + propertyEntry.getKey() + ".");
                    } else if (property.getValue(propertyEntry.getValue()).isEmpty()) {
                        errors.add(
                            "State property " + propertyEntry.getKey() + " on " + blockId
                                + " does not accept value " + propertyEntry.getValue() + "."
                        );
                    }
                }
            } else if (!NeoForgeCropRules.hasBuiltInMaturityRule(block)) {
                warnings.add(
                    "Crop override " + blockId
                        + " is inactive because the block is not a CropBlock or supported vanilla crop and has no matureState."
                );
            }
        }

        return new Inspection(errors, warnings);
    }
}
