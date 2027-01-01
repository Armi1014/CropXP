package net.laslow.cropxp;

import com.mojang.brigadier.Command;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.laslow.cropxp.config.CropXPConfig;
import net.laslow.cropxp.gameplay.HarvestDeduplicator;
import net.laslow.cropxp.gameplay.HarvestStats;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import static net.minecraft.server.command.CommandManager.literal;

public final class CropXP implements ModInitializer {
    private static final HarvestDeduplicator DEDUPLICATOR = new HarvestDeduplicator();
    private static final Map<String, PendingHarvest> PENDING_RIGHT_CLICKS = new LinkedHashMap<>();

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            HarvestStats.start(server.getSavePath(net.minecraft.util.WorldSavePath.ROOT));
            DEDUPLICATOR.clear();
            PENDING_RIGHT_CLICKS.clear();
            CropXPServices.initialize(
                FabricLoader.getInstance().getConfigDir(),
                FabricCropRules::inspect,
                message -> System.err.println("[CropXP] " + message)
            );
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            HarvestStats.stop();
            DEDUPLICATOR.clear();
            PENDING_RIGHT_CLICKS.clear();
        });
        FabricCropXPNetworking.registerServer();
        registerCommands();
        registerHarvestEvents();
    }

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
            AdminCommands.attach(literal("cropxp"), FabricPermissions::canManage,
                (source, message) -> source.sendFeedback(() -> Text.literal(message), false),
                (source, message) -> source.sendError(Text.literal(message)))
                .then(literal("stats").executes(context -> {
                    var player = context.getSource().getPlayerOrThrow();
                    var panel = Text.empty();
                    HarvestStats.render(player.getUuid(), (color, part) ->
                        panel.append(Text.literal(part).formatted(net.minecraft.util.Formatting.valueOf(color.name()))));
                    player.sendMessage(panel, false);
                    return 1;
                }))
                .then(literal("config").executes(context -> {
                    ServerPlayerEntity player;
                    try {
                        player = context.getSource().getPlayerOrThrow();
                    } catch (Exception exception) {
                        context.getSource().sendError(Text.literal("/cropxp config must be used by a player."));
                        return 0;
                    }
                    if (!FabricCropXPNetworking.sendSnapshot(player)) {
                        player.sendMessage(Text.literal("CropXP's configuration screen requires CropXP on your client."), false);
                        return 0;
                    }
                    return Command.SINGLE_SUCCESS;
                }))
        ));
    }

    private static void registerHarvestEvents() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerWorld serverWorld)) {
                return;
            }
            if (!(player instanceof FakePlayer)) {
                award(serverWorld, player, pos, state, false);
            }
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity serverPlayer)
                || player instanceof FakePlayer) {
                return ActionResult.PASS;
            }
            BlockPos pos = hitResult.getBlockPos().toImmutable();
            CropXPConfig config = CropXPServices.config().currentView();
            if (!config.enabled || !config.awardOnRightClick) {
                return ActionResult.PASS;
            }
            var before = serverWorld.getBlockState(pos);
            if (!FabricCropRules.isMature(before, config)) {
                return ActionResult.PASS;
            }
            String key = harvestKey(serverWorld, FabricCropRules.canonicalPos(before, pos));
            PENDING_RIGHT_CLICKS.put(key, new PendingHarvest(serverPlayer, serverWorld, pos, before));
            return ActionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            HarvestStats.tick();
            if (PENDING_RIGHT_CLICKS.isEmpty()) {
                return;
            }
            PendingHarvest[] pending = PENDING_RIGHT_CLICKS.values().toArray(PendingHarvest[]::new);
            PENDING_RIGHT_CLICKS.clear();
            for (PendingHarvest harvest : pending) {
                var after = harvest.world().getBlockState(harvest.pos());
                if (after.getBlock() != harvest.before().getBlock()) {
                    continue;
                }
                CropXPConfig config = CropXPServices.config().currentView();
                if (FabricCropRules.isMature(harvest.before(), config) && !FabricCropRules.isMature(after, config)) {
                    award(harvest.world(), harvest.player(), harvest.pos(), harvest.before(), true);
                }
            }
        });
    }

    private static void award(ServerWorld world, net.minecraft.entity.player.PlayerEntity player, BlockPos pos, net.minecraft.block.BlockState state, boolean rightClick) {
        CropXPConfig config = CropXPServices.config().currentView();
        if (!config.enabled || !FabricCropRules.isMature(state, config)) {
            return;
        }
        String blockId = FabricCropRules.blockId(state);
        CropXPConfig.EffectiveCropSettings settings = config.settingsFor(blockId);
        if (!CropXPCommon.isEligible(
            config,
            settings,
            player.isCreative(),
            player.isSpectator(),
            true,
            rightClick
        )) {
            return;
        }
        BlockPos canonicalPos = FabricCropRules.canonicalPos(state, pos);
        String key = harvestKey(world, canonicalPos);
        int xp = HarvestStats.reward(DEDUPLICATOR, key, world.getTime(), player.getUuid(), settings,
            () -> world.getRandom().nextDouble());
        if (xp > 0) ExperienceOrbEntity.spawn(world, Vec3d.ofCenter(canonicalPos), xp);
    }

    private static String harvestKey(ServerWorld world, BlockPos pos) {
        return world.getRegistryKey().getValue() + "|" + pos.asLong();
    }

    private record PendingHarvest(
        ServerPlayerEntity player,
        ServerWorld world,
        BlockPos pos,
        net.minecraft.block.BlockState before
    ) {
    }
}
