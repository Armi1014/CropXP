package net.laslow.cropxp.forge;

import com.mojang.brigadier.Command;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.laslow.cropxp.AdminCommands;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.CropXPServices;
import net.laslow.cropxp.CropXP;
import net.laslow.cropxp.config.CropXPConfig;
import net.laslow.cropxp.gameplay.HarvestDeduplicator;
import net.laslow.cropxp.gameplay.HarvestStats;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

public final class ForgeCropXPEvents {
    private final HarvestDeduplicator deduplicator = new HarvestDeduplicator();
    private final Map<HarvestKey, PendingRightClick> pendingRightClicks = new LinkedHashMap<>();

    @SubscribeEvent
    public void onServerAboutToStart(ServerAboutToStartEvent event) {
        HarvestStats.start(event.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT));
        deduplicator.clear();
        pendingRightClicks.clear();
        CropXP.initializeServerConfig();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        HarvestStats.stop();
        deduplicator.clear();
        pendingRightClicks.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getPlayer() instanceof ServerPlayer player) || isFakePlayer(level, player)) {
            return;
        }

        CropXPConfig config = CropXPServices.config().currentView();
        BlockState state = event.getState();
        String blockId = ForgeCropSupport.blockId(state);
        CropXPConfig.EffectiveCropSettings settings = config.settingsFor(blockId);
        boolean mature = ForgeCropSupport.isMature(state, config);
        if (!CropXPCommon.isEligible(
            config,
            settings,
            player.isCreative(),
            player.isSpectator(),
            mature,
            false
        )) {
            return;
        }

        BlockPos rewardPosition = ForgeCropSupport.canonicalPosition(state, event.getPos());
        String rewardKey = rewardKey(level.dimension(), rewardPosition);
        int experience = HarvestStats.reward(deduplicator, rewardKey,
            level.getGameTime(), player.getUUID(), settings, () -> level.random.nextDouble());
        if (experience > 0) {
            if (player.isCreative()) {
                // Forge's creative break path returns before BreakEvent's exp value is emitted.
                ExperienceOrb.award(level, Vec3.atCenterOf(rewardPosition), experience);
            } else {
                event.setExpToDrop(event.getExpToDrop() + experience);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getSide() != LogicalSide.SERVER || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || isFakePlayer(level, player)) {
            return;
        }

        CropXPConfig config = CropXPServices.config().currentView();
        if (!config.enabled || !config.awardOnRightClick) {
            return;
        }
        BlockPos position = event.getPos().immutable();
        BlockState before = level.getBlockState(position);
        if (!ForgeCropSupport.isMature(before, config)) {
            return;
        }

        HarvestKey key = new HarvestKey(
            level.dimension(),
            ForgeCropSupport.canonicalPosition(before, position)
        );
        pendingRightClicks.put(key, new PendingRightClick(player.getUUID(), position, before, config));
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        HarvestStats.tick();
        if (pendingRightClicks.isEmpty()) {
            return;
        }

        MinecraftServer server = event.getServer();
        Map<HarvestKey, PendingRightClick> pending = new LinkedHashMap<>(pendingRightClicks);
        pendingRightClicks.clear();
        for (Map.Entry<HarvestKey, PendingRightClick> entry : pending.entrySet()) {
            HarvestKey key = entry.getKey();
            PendingRightClick harvest = entry.getValue();
            ServerLevel level = server.getLevel(key.dimension());
            ServerPlayer player = server.getPlayerList().getPlayer(harvest.playerId());
            if (level == null || player == null || !level.hasChunkAt(harvest.observedPosition())) {
                continue;
            }

            BlockState after = level.getBlockState(harvest.observedPosition());
            if (harvest.before().getBlock() != after.getBlock()
                || !ForgeCropSupport.isMature(harvest.before(), harvest.config())
                || ForgeCropSupport.isMature(after, harvest.config())) {
                continue;
            }

            String blockId = ForgeCropSupport.blockId(harvest.before());
            CropXPConfig.EffectiveCropSettings settings = harvest.config().settingsFor(blockId);
            if (!CropXPCommon.isEligible(
                harvest.config(),
                settings,
                player.isCreative(),
                player.isSpectator(),
                true,
                true
            )) {
                continue;
            }

            String rewardKey = rewardKey(key.dimension(), key.position());
            int experience = HarvestStats.reward(deduplicator, rewardKey,
                level.getGameTime(), player.getUUID(), settings, () -> level.random.nextDouble());
            if (experience > 0) {
                ExperienceOrb.award(level, Vec3.atCenterOf(key.position()), experience);
            }
        }
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
            AdminCommands.attach(Commands.literal(CropXPCommon.MOD_ID), source -> source.hasPermission(4),
                (source, message) -> source.sendSuccess(() -> Component.literal(message), false),
                (source, message) -> source.sendFailure(Component.literal(message)))
                .then(Commands.literal("stats").executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    var panel = Component.empty();
                    HarvestStats.render(player.getUUID(), (color, part) ->
                        panel.append(Component.literal(part).withStyle(net.minecraft.ChatFormatting.valueOf(color.name()))));
                    player.sendSystemMessage(panel);
                    return 1;
                }))
                .then(Commands.literal("config").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (!ForgeCropXPNetwork.canSendTo(player)) {
                        context.getSource().sendFailure(Component.literal(
                            "CropXP must be installed on your client to open the configuration screen."
                        ));
                        return 0;
                    }
                    ForgeCropXPNetwork.sendSnapshot(player);
                    return Command.SINGLE_SUCCESS;
                }))
        );
    }

    private static String rewardKey(ResourceKey<Level> dimension, BlockPos position) {
        return dimension.location() + ":" + position.asLong();
    }

    private static boolean isFakePlayer(ServerLevel level, ServerPlayer player) {
        // Compare by identity even when a machine copies its owner's UUID.
        return level.getServer().getPlayerList().getPlayer(player.getUUID()) != player;
    }

    private record HarvestKey(ResourceKey<Level> dimension, BlockPos position) {
    }

    private record PendingRightClick(UUID playerId, BlockPos observedPosition, BlockState before, CropXPConfig config) {
    }
}
