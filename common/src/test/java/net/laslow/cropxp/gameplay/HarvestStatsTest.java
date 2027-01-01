package net.laslow.cropxp.gameplay;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.laslow.cropxp.config.CropXPConfig.EffectiveCropSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

final class HarvestStatsTest {
    @TempDir Path world;
    private final UUID player = UUID.randomUUID();
    private final HarvestDeduplicator dedup = new HarvestDeduplicator();

    @AfterEach void close() {
        HarvestStats.stop();
    }

    private int harvest(long tick, double chance) {
        return HarvestStats.reward(dedup, "farm|1", tick, player,
            new EffectiveCropSettings(true, 3, 3, chance), () -> 0.7);
    }

    @Test void countsMissedRollsOnceAndKeepsPlayersSeparate() {
        HarvestStats.start(world);
        assertEquals(0, harvest(1, 0.5));
        assertEquals(0, harvest(1, 1));
        assertEquals(0, harvest(2, 1));
        assertEquals(3, harvest(3, 1));
        assertEquals(new HarvestStats.Totals(2, 3), HarvestStats.totals(player));
        assertEquals(new HarvestStats.Totals(0, 0), HarvestStats.totals(UUID.randomUUID()));
        StringBuilder panel = new StringBuilder();
        HarvestStats.render(player, (color, text) -> panel.append(text));
        assertTrue(panel.toString().contains("2 harvests"));
        assertTrue(panel.toString().contains("+3 XP"));
    }

    @Test void periodicAndShutdownSavesAreWorldSpecific() throws Exception {
        HarvestStats.start(world);
        harvest(1, 1);
        Path file = world.resolve("data/cropxp/" + player + ".txt");
        assertFalse(Files.exists(file));
        for (int i = 0; i < 1200; i++) HarvestStats.tick();
        assertEquals("1 3", Files.readString(file).trim());
        harvest(4, 1);
        HarvestStats.start(world.resolve("another"));
        assertEquals(0, HarvestStats.totals(player).xp());
        HarvestStats.start(world);
        assertEquals(new HarvestStats.Totals(2, 6), HarvestStats.totals(player));
    }

    @Test void preservesDamagedDataWithoutInterruptingXp() throws Exception {
        Path file = Files.createDirectories(world.resolve("data/cropxp")).resolve(player + ".txt");
        Files.writeString(file, "broken");
        HarvestStats.start(world);
        assertEquals(3, harvest(1, 1));
        HarvestStats.stop();
        assertEquals("broken", Files.readString(file));
    }
}
