package net.laslow.cropxp.neoforge;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

public final class NeoForgeRegistryAdapter {
    private NeoForgeRegistryAdapter() {
    }

    public static Block findBlock(String blockId) {
        ResourceLocation id = ResourceLocation.tryParse(blockId);
        return id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
    }

    public static String blockId(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }
}
