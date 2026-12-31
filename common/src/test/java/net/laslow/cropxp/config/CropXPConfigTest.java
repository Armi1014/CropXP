package net.laslow.cropxp.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.gameplay.HarvestDeduplicator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class CropXPConfigTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void defaultsPreserveOriginalGameplay() {
        CropXPConfig config = new CropXPConfig();
        assertTrue(config.enabled);
        assertEquals(1, config.xp.min);
        assertEquals(3, config.xp.max);
        assertEquals(1.0D, config.chance);
        assertFalse(config.allowCreative);
        assertTrue(config.awardOnBreak);
        assertTrue(config.awardOnRightClick);
        assertTrue(config.automaticCropBlockDetection);
        assertTrue(config.crops.isEmpty());
        assertTrue(CropXPConfigValidator.validate(config).isEmpty());
    }

    @Test
    void jsonRoundTripAndOverridesInheritGlobals() {
        CropXPConfig config = new CropXPConfig();
        config.xp = new CropXPConfig.XpRange(4, 9);
        config.chance = 0.75D;
        CropXPConfig.CropOverride override = new CropXPConfig.CropOverride();
        override.xpMax = 12;
        override.chance = 0.25D;
        override.matureState.put("age", "7");
        config.crops.put("example:corn", override);

        CropXPConfig decoded = CropXPConfigCodec.parse(CropXPConfigCodec.toJson(config));
        CropXPConfig.EffectiveCropSettings settings = decoded.settingsFor("example:corn");
        assertEquals(4, settings.xpMin());
        assertEquals(12, settings.xpMax());
        assertEquals(0.25D, settings.chance());
        assertEquals("7", decoded.crops.get("example:corn").matureState.get("age"));
    }

    @Test
    void validationRejectsBoundsAndMalformedIdentifiers() {
        CropXPConfig config = new CropXPConfig();
        config.xp.min = 0;
        config.xp.max = 1_001;
        config.chance = 1.1D;
        config.crops.put("Not A Block", new CropXPConfig.CropOverride());
        List<String> errors = CropXPConfigValidator.validate(config);
        assertTrue(errors.size() >= 4);
    }

    @Test
    void chanceAndXpBoundariesAreDeterministic() {
        assertFalse(CropXPCommon.passesChance(0.0D, 0.0D));
        assertTrue(CropXPCommon.passesChance(1.0D, 0.999999D));
        assertTrue(CropXPCommon.passesChance(0.5D, 0.499999D));
        assertFalse(CropXPCommon.passesChance(0.5D, 0.5D));
        assertEquals(1, CropXPCommon.xpFromRoll(1, 3, 0));
        assertEquals(3, CropXPCommon.xpFromRoll(1, 3, 2));
        assertEquals(1, CropXPCommon.xpFromRoll(1, 3, 3));
        AtomicInteger rolls = new AtomicInteger();
        assertFalse(CropXPCommon.rollChance(0.0D, () -> rolls.incrementAndGet()));
        assertTrue(CropXPCommon.rollChance(1.0D, () -> rolls.incrementAndGet()));
        assertEquals(0, rolls.get());
    }

    @Test
    void gameplayDecisionHonorsModePlayerAndCropSettings() {
        CropXPConfig config = new CropXPConfig();
        CropXPConfig.EffectiveCropSettings settings = config.settingsFor("minecraft:wheat");
        assertTrue(CropXPCommon.shouldAwardCropXp(config, settings, false, false, true, false, 0.5D));
        assertFalse(CropXPCommon.shouldAwardCropXp(config, settings, false, false, false, false, 0.0D));
        assertFalse(CropXPCommon.shouldAwardCropXp(config, settings, true, false, true, false, 0.0D));
        assertFalse(CropXPCommon.shouldAwardCropXp(config, settings, false, true, true, false, 0.0D));

        config.allowCreative = true;
        assertTrue(CropXPCommon.shouldAwardCropXp(config, settings, true, false, true, false, 0.0D));
        config.awardOnBreak = false;
        assertFalse(CropXPCommon.shouldAwardCropXp(config, settings, false, false, true, false, 0.0D));
        config.awardOnRightClick = false;
        assertFalse(CropXPCommon.shouldAwardCropXp(config, settings, false, false, true, true, 0.0D));
        assertFalse(CropXPCommon.isEligible(config, settings, false, false, true, true));
    }

    @Test
    void deduplicatorSuppressesSameHarvestWithinOneTick() {
        HarvestDeduplicator deduplicator = new HarvestDeduplicator();
        assertTrue(deduplicator.claim("player|world|pos", 10L));
        assertFalse(deduplicator.claim("player|world|pos", 10L));
        assertFalse(deduplicator.claim("player|world|pos", 11L));
        assertTrue(deduplicator.claim("player|world|pos", 12L));
        assertTrue(deduplicator.claim("player|world|pos", 0L));
        deduplicator.clear();
        assertTrue(deduplicator.claim("player|world|pos", 0L));
    }

    @Test
    void failedRollCannotBeRetriedByAnotherHarvestCallback() {
        var dedup = new HarvestDeduplicator();
        var rolls = new AtomicInteger();
        assertFalse(dedup.rollOnce("world|1", 10, .5, () -> rolls.incrementAndGet()));
        assertFalse(dedup.rollOnce("world|1", 10, .5, () -> 0));
        assertFalse(dedup.rollOnce("world|1", 11, .5, () -> 0));
        assertTrue(dedup.rollOnce("world|1", 12, .5, () -> 0));
        assertEquals(1, rolls.get());
        assertTrue(dedup.claim("other|1", 12));
        assertTrue(dedup.claim("world|1", 15));
        assertTrue(dedup.claim("world|1", 14));
    }

    @Test
    void massHarvestKeepsOnlyTheCurrentAndPreviousTicks() {
        var dedup = new HarvestDeduplicator();
        for (int i = 0; i < 10_000; i++) assertTrue(dedup.claim("world|" + i, 5));
        for (int i = 0; i < 10_000; i++) assertFalse(dedup.claim("world|" + i, 6));
        for (int i = 0; i < 10_000; i++) assertTrue(dedup.claim("world|" + i, 7));
    }

    @Test
    void managerCreatesConfigAndRejectsStaleRevision() throws Exception {
        Path path = temporaryDirectory.resolve("config").resolve("cropxp.json");
        CropXPConfigManager manager = new CropXPConfigManager(path, CropConfigEnvironment.NONE, ignored -> { });
        manager.load();
        assertTrue(Files.isRegularFile(path));

        CropXPConfigManager.Snapshot snapshot = manager.snapshot(true);
        CropXPConfig edited = CropXPConfigCodec.parse(snapshot.json());
        edited.xp.min = 5;
        edited.xp.max = 8;
        CropXPConfigManager.UpdateResult saved = manager.applyUpdate(snapshot.revision(), CropXPConfigCodec.toJson(edited));
        assertTrue(saved.success());
        assertEquals(5, manager.current().xp.min);
        assertTrue(Files.isRegularFile(path.resolveSibling("cropxp.json.bak")));

        CropXPConfigManager.UpdateResult stale = manager.applyUpdate(snapshot.revision(), CropXPConfigCodec.toJson(edited));
        assertFalse(stale.success());
        assertTrue(stale.message().contains("changed"));
    }

    @Test
    void malformedFileRemainsUntouchedAndCannotBeOverwritten() throws Exception {
        Path path = temporaryDirectory.resolve("cropxp.json");
        String malformed = "{ definitely not json";
        Files.writeString(path, malformed, StandardCharsets.UTF_8);
        CropXPConfigManager manager = new CropXPConfigManager(path, CropConfigEnvironment.NONE, ignored -> { });
        manager.load();

        CropXPConfigManager.Snapshot snapshot = manager.snapshot(true);
        assertFalse(snapshot.canEdit());
        assertTrue(snapshot.unavailableReason() != null);
        CropXPConfigManager.UpdateResult result = manager.applyUpdate(snapshot.revision(), CropXPConfigCodec.toJson(new CropXPConfig()));
        assertFalse(result.success());
        assertEquals(malformed, Files.readString(path, StandardCharsets.UTF_8));
    }

    @Test
    void unresolvedBlocksProduceWarningsWithoutInvalidatingConfig() throws Exception {
        Path path = temporaryDirectory.resolve("cropxp.json");
        CropXPConfig config = new CropXPConfig();
        config.crops.put("missing:crop", new CropXPConfig.CropOverride());
        Files.writeString(path, CropXPConfigCodec.toJson(config), StandardCharsets.UTF_8);
        CropConfigEnvironment environment = ignored -> new CropConfigEnvironment.Inspection(
            List.of(),
            List.of("missing:crop is unresolved and inactive.")
        );
        CropXPConfigManager manager = new CropXPConfigManager(path, environment, ignored -> { });
        manager.load();
        assertTrue(manager.snapshot(true).warnings().get(0).contains("unresolved"));
    }

    @Test
    void invalidUpdateLeavesRuntimeAndDiskUntouched() throws Exception {
        Path path = temporaryDirectory.resolve("cropxp.json");
        CropXPConfigManager manager = new CropXPConfigManager(path, CropConfigEnvironment.NONE, ignored -> { });
        manager.load();
        CropXPConfigManager.Snapshot before = manager.snapshot(true);
        String diskBefore = Files.readString(path, StandardCharsets.UTF_8);
        CropXPConfig invalid = CropXPConfigCodec.parse(before.json());
        invalid.xp.min = 20;
        invalid.xp.max = 2;

        CropXPConfigManager.UpdateResult result = manager.applyUpdate(before.revision(), CropXPConfigCodec.toJson(invalid));
        assertFalse(result.success());
        assertEquals(before.revision(), manager.snapshot(true).revision());
        assertEquals(diskBefore, Files.readString(path, StandardCharsets.UTF_8));
        assertEquals(1, manager.current().xp.min);
    }

    @Test
    void overridePreviewUsesLiveLimitsAndDoesNotMutateDraft() {
        String json = "{\"minecraft:wheat\":{\"xpMin\":4}}";
        assertTrue(ConfigEditorModel.validateOverrides(json, 5, 8).isEmpty());
        assertFalse(ConfigEditorModel.validateOverrides(json, 1, 3).isEmpty());
        assertFalse(ConfigEditorModel.validateOverrides("{}", 8, 3).isEmpty());
        assertFalse(ConfigEditorModel.validateOverrides("{}", null, 3).isEmpty());
    }

    @Test
    void editorRejectsStructurallyInvalidServerSnapshot() {
        CropXPConfigManager.Snapshot snapshot = new CropXPConfigManager.Snapshot(
            "{\"schemaVersion\":1,\"xp\":null,\"crops\":{}}",
            1L,
            true,
            List.of(),
            null
        );
        assertThrows(IllegalArgumentException.class, () -> ConfigEditorModel.fromSnapshot(snapshot));
    }

    @Test
    void snapshotDiagnosticsAreBounded() throws Exception {
        Path path = temporaryDirectory.resolve("warnings").resolve("cropxp.json");
        CropConfigEnvironment noisyEnvironment = ignored -> new CropConfigEnvironment.Inspection(
            List.of(),
            java.util.stream.IntStream.range(0, 100)
                .mapToObj(index -> "warning-" + index + "-" + "x".repeat(1_000))
                .toList()
        );
        CropXPConfigManager manager = new CropXPConfigManager(path, noisyEnvironment, ignored -> { });
        manager.load();
        CropXPConfigManager.Snapshot snapshot = manager.snapshot(true);
        assertTrue(snapshot.warnings().size() <= 33);
        assertTrue(String.join("\n", snapshot.warnings()).length() < CropXPCommon.MAX_CONFIG_BYTES);
    }
}
