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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.commands.Commands.literal;

public final class CropXP implements ModInitializer {
    private static final HarvestDeduplicator DEDUPLICATOR = new HarvestDeduplicator();
    private static final Map<String, PendingHarvest> PENDING_RIGHT_CLICKS = new LinkedHashMap<>();

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            DEDUPLICATOR.clear();
            PENDING_RIGHT_CLICKS.clear();
            CropXPServices.initialize(
                FabricLoader.getInstance().getConfigDir(),
                FabricCropRules::inspect,
                message -> System.err.println("[CropXP] " + message)
            );
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            DEDUPLICATOR.clear();
            PENDING_RIGHT_CLICKS.clear();
        });
        FabricCropXPNetworking.registerServer();
        registerCommands();
        registerHarvestEvents();
    }

    private static void registerCommands() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
            AdminCommands.attach(literal("cropxp"), source -> source.permissions().hasPermission(Permissions.COMMANDS_OWNER),
                (source, message) -> source.sendSuccess(() -> Component.literal(message), false),
                (source, message) -> source.sendFailure(Component.literal(message)))
                .then(literal("config").executes(context -> {
                    ServerPlayer player;
                    try {
                        player = context.getSource().getPlayerOrException();
                    } catch (Exception exception) {
                        context.getSource().sendFailure(Component.literal("/cropxp config must be used by a player."));
                        return 0;
                    }
                    if (!FabricCropXPNetworking.sendSnapshot(player)) {
                        player.sendSystemMessage(Component.literal("CropXP's configuration screen requires CropXP on your client."));
                        return 0;
                    }
                    return Command.SINGLE_SUCCESS;
                }))
        ));
    }

    private static void registerHarvestEvents() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerLevel serverWorld)) {
                return;
            }
            if (!(player instanceof FakePlayer)) {
                award(serverWorld, player, pos, state, false);
            }
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!(world instanceof ServerLevel serverWorld) || !(player instanceof ServerPlayer serverPlayer)
                || player instanceof FakePlayer) {
                return InteractionResult.PASS;
            }
            BlockPos pos = hitResult.getBlockPos().immutable();
            CropXPConfig config = CropXPServices.config().currentView();
            if (!config.enabled || !config.awardOnRightClick) {
                return InteractionResult.PASS;
            }
            var before = serverWorld.getBlockState(pos);
            if (!FabricCropRules.isMature(before, config)) {
                return InteractionResult.PASS;
            }
            String key = harvestKey(serverWorld, FabricCropRules.canonicalPos(before, pos));
            PENDING_RIGHT_CLICKS.put(key, new PendingHarvest(serverPlayer, serverWorld, pos, before));
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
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

    private static void award(ServerLevel world, Player player, BlockPos pos, BlockState state, boolean rightClick) {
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
        if (!DEDUPLICATOR.rollOnce(key, world.getGameTime(), settings.chance(), () -> world.getRandom().nextDouble())) {
            return;
        }
        ExperienceOrb.award(world, Vec3.atCenterOf(canonicalPos), CropXPCommon.randomCropXp(settings));
    }

    private static String harvestKey(ServerLevel world, BlockPos pos) {
        return world.dimension().identifier() + "|" + pos.asLong();
    }

    private record PendingHarvest(
        ServerPlayer player,
        ServerLevel world,
        BlockPos pos,
        BlockState before
    ) {
    }
}
