package net.laslow.cropxp.gameplay;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.DoubleSupplier;
import net.laslow.cropxp.CropXPCommon;
import net.laslow.cropxp.config.CropXPConfig.EffectiveCropSettings;

/** Server-thread only. Counts eligible harvests, including unsuccessful chance rolls. */
public final class HarvestStats {
    public enum Color { DARK_GRAY, GOLD, GREEN, GRAY, WHITE }
    public record Totals(long crops, long xp) {}

    private static final Map<UUID, Entry> players = new HashMap<>();
    private static Path directory;
    private static int ticks;

    private static final class Entry {
        long crops;
        long xp;
        boolean dirty;
        boolean unreadable;
    }

    private HarvestStats() {}

    public static void start(Path world) {
        stop();
        directory = world.resolve("data").resolve("cropxp");
    }

    public static void stop() {
        flush();
        players.clear();
        directory = null;
        ticks = 0;
    }

    public static void tick() {
        if (++ticks == 1200) {
            flush();
            ticks = 0;
        }
    }

    public static int reward(HarvestDeduplicator dedup, String key, long time, UUID player,
                             EffectiveCropSettings settings, DoubleSupplier random) {
        if (!dedup.claim(key, time)) return 0;
        int xp = CropXPCommon.rollChance(settings.chance(), random) ? CropXPCommon.randomCropXp(settings) : 0;
        if (directory != null) {
            Entry entry = players.computeIfAbsent(player, HarvestStats::load);
            if (!entry.unreadable) {
                entry.crops++;
                entry.xp += xp;
                entry.dirty = true;
            }
        }
        return xp;
    }

    public static Totals totals(UUID player) {
        Entry entry = players.computeIfAbsent(player, HarvestStats::load);
        return new Totals(entry.crops, entry.xp);
    }

    public static void render(UUID player, BiConsumer<Color, String> write) {
        Totals stats = totals(player);
        write.accept(Color.DARK_GRAY, "▌ ");
        write.accept(Color.GOLD, "Crop");
        write.accept(Color.GREEN, "XP");
        write.accept(Color.GRAY, "  /  Harvest stats");
        if (players.get(player).unreadable) {
            write.accept(Color.GRAY, "\nStats unavailable. Check the server log.");
            return;
        }
        write.accept(Color.DARK_GRAY, "\n▌ ");
        write.accept(Color.WHITE, String.format(Locale.ROOT, "%,d", stats.crops()));
        write.accept(Color.GRAY, stats.crops() == 1 ? " harvest    " : " harvests    ");
        write.accept(Color.GREEN, String.format(Locale.ROOT, "+%,d XP", stats.xp()));
        write.accept(Color.DARK_GRAY, "\n▌ ");
        write.accept(Color.GRAY, "This world  •  XP dropped");
    }

    private static Entry load(UUID player) {
        Entry entry = new Entry();
        if (directory == null) return entry;
        Path file = directory.resolve(player + ".txt");
        if (Files.notExists(file)) return entry;
        try {
            if (Files.size(file) > 64) throw new IOException("Oversized stats file");
            String[] values = Files.readString(file).trim().split(" ");
            if (values.length != 2) throw new IOException("Expected crops and XP");
            long crops = Long.parseLong(values[0]);
            long xp = Long.parseLong(values[1]);
            if (crops < 0 || xp < 0) throw new IOException("Negative stats");
            entry.crops = crops;
            entry.xp = xp;
        } catch (IOException | NumberFormatException e) {
            entry.unreadable = true;
            System.err.println("[CropXP] Leaving unreadable stats unchanged: " + file + " (" + e + ")");
        }
        return entry;
    }

    private static void flush() {
        if (directory == null) return;
        players.entrySet().removeIf(item -> {
            Entry entry = item.getValue();
            if (!entry.dirty) return true;
            Path file = directory.resolve(item.getKey() + ".txt");
            Path temp = directory.resolve(item.getKey() + ".tmp");
            try {
                Files.createDirectories(directory);
                Files.writeString(temp, entry.crops + " " + entry.xp + "\n");
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
                entry.dirty = false;
                return false;
            } catch (IOException e) {
                System.err.println("[CropXP] Could not save stats: " + file + " (" + e + ")");
                return false;
            }
        });
    }
}
