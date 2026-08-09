package net.laslow.cropxp.neoforge;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.CropXPServices;
import net.laslow.cropxp.config.CropXPConfig;
import net.laslow.cropxp.gameplay.HarvestDeduplicator;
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
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

public final class NeoForgeGameplayEvents {
    private HarvestDeduplicator deduplicator = new HarvestDeduplicator();
    private final Map<PendingKey, PendingRightClick> pendingRightClicks = new LinkedHashMap<>();

    @SubscribeEvent
    public void onServerAboutToStart(ServerAboutToStartEvent event) {
        deduplicator = new HarvestDeduplicator();
        pendingRightClicks.clear();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        deduplicator.clear();
        pendingRightClicks.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = false)
    public void onBlockBreak(BreakBlockEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        Player player = event.getPlayer();
        if (player instanceof FakePlayer) {
            return;
        }
        CropXPConfig config = CropXPServices.config().currentView();
        NeoForgeCropRules.Evaluation evaluation = NeoForgeCropRules.evaluate(event.getState(), config);
        if (evaluation == null || !evaluation.mature()) {
            return;
        }

        award(level, player, NeoForgeCropRules.canonicalPosition(event.getState(), event.getPos()), config, evaluation, false);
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

        if (!CropXPCommon.rollChance(
            evaluation.settings().chance(),
            ThreadLocalRandom.current()::nextDouble
        )) {
            return;
        }

        String dedupeKey = level.dimension() + "|" + pos.asLong();
        if (!deduplicator.claim(dedupeKey, level.getGameTime())) {
            return;
        }

        ExperienceOrb.award(level, Vec3.atCenterOf(pos), CropXPCommon.randomCropXp(evaluation.settings()));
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
