package net.laslow.cropxp.forge;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.laslow.cropxp.config.CropConfigEnvironment;
import net.laslow.cropxp.config.CropXPConfig;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

public final class ForgeCropConfigEnvironment implements CropConfigEnvironment {
    @Override
    public Inspection inspect(CropXPConfig config) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        for (Map.Entry<String, CropXPConfig.CropOverride> entry : config.crops.entrySet()) {
            String blockId = entry.getKey();
            CropXPConfig.CropOverride override = entry.getValue();
            BlockState defaultState = ForgeCropSupport.defaultState(blockId);
            if (defaultState == null) {
                warnings.add(blockId + " is unresolved and inactive until its block is available.");
                continue;
            }

            if (override.matureState != null) {
                for (Map.Entry<String, String> matureProperty : override.matureState.entrySet()) {
                    Property<?> property = defaultState.getBlock().getStateDefinition().getProperty(matureProperty.getKey());
                    if (property == null) {
                        errors.add(blockId + " has no state property named " + matureProperty.getKey() + ".");
                    } else if (!ForgeCropSupport.propertyAllowsValue(property, matureProperty.getValue())) {
                        errors.add(
                            blockId + " state property " + matureProperty.getKey()
                                + " does not allow value " + matureProperty.getValue() + "."
                        );
                    }
                }
            }

            if ((override.matureState == null || override.matureState.isEmpty())
                && !ForgeCropSupport.isKnownCrop(defaultState)) {
                warnings.add(blockId + " is inactive because it needs at least one matureState property.");
            }
        }
        return new Inspection(errors, warnings);
    }
}
