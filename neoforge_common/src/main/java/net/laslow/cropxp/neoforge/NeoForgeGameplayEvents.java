package net.laslow.cropxp.neoforge;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.CropXPServices;
import net.laslow.cropxp.config.CropXPConfig;
import net.laslow.cropxp.gameplay.HarvestDeduplicator;
import net.laslow.cropxp.gameplay.HarvestStats;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

public final class NeoForgeGameplayEvents {
    private final HarvestDeduplicator deduplicator = new HarvestDeduplicator();
    private final Map<PendingKey, BlockEvent.BreakEvent> pendingBreaks = new LinkedHashMap<>();
    private final Map<PendingKey, PendingRightClick> pendingRightClicks = new LinkedHashMap<>();

    @SubscribeEvent
    public void onServerAboutToStart(ServerAboutToStartEvent event) {
        HarvestStats.start(event.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT));
        deduplicator.clear();
        pendingBreaks.clear();
        pendingRightClicks.clear();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        HarvestStats.stop();
        deduplicator.clear();
        pendingBreaks.clear();
        pendingRightClicks.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = false)
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (!(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        CropXPConfig config = CropXPServices.config().currentView();
        NeoForgeCropRules.Evaluation evaluation = NeoForgeCropRules.evaluate(event.getState(), config);
        if (evaluation == null || !evaluation.mature()) {
            return;
        }

        // The break event is cancellable. Recheck both the final event and the block
        // at tick end before issuing XP, including for creative-mode breaks.
        BlockPos pos = NeoForgeCropRules.canonicalPosition(event.getState(), event.getPos());
        pendingBreaks.put(new PendingKey(level.dimension().toString(), pos.asLong()), event);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = false)
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player instanceof FakePlayer) {
            return;
        }

        BlockPos pos = event.getPos().immutable();
        BlockState before = level.getBlockState(pos);
        CropXPConfig config = CropXPServices.config().currentView();
        NeoForgeCropRules.Evaluation evaluation = NeoForgeCropRules.evaluate(before, config);
        if (evaluation == null || !evaluation.mature() || !config.awardOnRightClick) {
            return;
        }

        BlockPos rewardPosition = NeoForgeCropRules.canonicalPosition(before, pos);
        PendingKey key = new PendingKey(level.dimension().toString(), rewardPosition.asLong());
        pendingRightClicks.put(key, new PendingRightClick(player.getUUID(), level, pos, before));
    }

    @SubscribeEvent
    public void onServerTickPost(ServerTickEvent.Post event) {
        HarvestStats.tick();
        for (var harvest : pendingBreaks.values()) {
            if (harvest.isCanceled() || !(harvest.getLevel() instanceof ServerLevel level)
                || level.getServer() != event.getServer() || !level.hasChunkAt(harvest.getPos())
                || level.getBlockState(harvest.getPos()).equals(harvest.getState())) {
                continue;
            }
            CropXPConfig config = CropXPServices.config().currentView();
            var evaluation = NeoForgeCropRules.evaluate(harvest.getState(), config);
            if (evaluation != null && evaluation.mature()) {
                BlockPos pos = NeoForgeCropRules.canonicalPosition(harvest.getState(), harvest.getPos());
                award(level, harvest.getPlayer(), pos, config, evaluation, false);
            }
        }
        pendingBreaks.clear();
        if (pendingRightClicks.isEmpty()) {
            return;
        }

        var iterator = pendingRightClicks.values().iterator();
        while (iterator.hasNext()) {
            PendingRightClick pending = iterator.next();
            if (pending.level().getServer() != event.getServer()) {
                continue;
            }
            iterator.remove();

            ServerPlayer player = event.getServer().getPlayerList().getPlayer(pending.playerId());
            if (player == null || player.level() != pending.level()) {
                continue;
            }

            BlockState after = pending.level().getBlockState(pending.pos());
            if (after.getBlock() != pending.before().getBlock() || after.equals(pending.before())) {
                continue;
            }

            CropXPConfig config = CropXPServices.config().currentView();
            NeoForgeCropRules.Evaluation beforeEvaluation = NeoForgeCropRules.evaluate(pending.before(), config);
            NeoForgeCropRules.Evaluation afterEvaluation = NeoForgeCropRules.evaluate(after, config);
            if (beforeEvaluation == null || !beforeEvaluation.mature() || afterEvaluation == null || afterEvaluation.mature()) {
                continue;
            }

            BlockPos rewardPosition = NeoForgeCropRules.canonicalPosition(pending.before(), pending.pos());
            award(pending.level(), player, rewardPosition, config, beforeEvaluation, true);
        }
    }

    private void award(
        ServerLevel level,
        Player player,
        BlockPos pos,
        CropXPConfig config,
        NeoForgeCropRules.Evaluation evaluation,
        boolean rightClick
    ) {
        if (!CropXPCommon.isEligible(
            config,
            evaluation.settings(),
            player.isCreative(),
            player.isSpectator(),
            evaluation.mature(),
            rightClick
        )) {
            return;
        }

        String dedupeKey = level.dimension() + "|" + pos.asLong();
        int xp = HarvestStats.reward(deduplicator, dedupeKey, level.getGameTime(), player.getUUID(),
            evaluation.settings(), ThreadLocalRandom.current()::nextDouble);
        if (xp > 0) ExperienceOrb.award(level, Vec3.atCenterOf(pos), xp);
    }

    private record PendingKey(String dimension, long position) {
    }

    private record PendingRightClick(
        UUID playerId,
        ServerLevel level,
        BlockPos pos,
        BlockState before
    ) {
    }
}
