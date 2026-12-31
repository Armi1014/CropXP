package net.laslow.cropxp.gameplay;

import java.util.HashSet;
import java.util.Set;
import java.util.function.DoubleSupplier;
import net.laslow.cropxp.CropXPCommon;

/** One decision per dimension and crop position, including unsuccessful rolls. */
public final class HarvestDeduplicator {
    private Set<String> current = new HashSet<>();
    private Set<String> previous = Set.of();
    private long tick;

    public boolean rollOnce(String key, long gameTime, double chance, DoubleSupplier random) {
        return claim(key, gameTime) && CropXPCommon.rollChance(chance, random);
    }

    public synchronized boolean claim(String key, long gameTime) {
        if (gameTime != tick) {
            previous = gameTime > tick && gameTime - tick == 1L ? current : Set.of();
            current = new HashSet<>();
            tick = gameTime;
        }
        // A rejected duplicate must not extend the window.
        return !previous.contains(key) && current.add(key);
    }

    public synchronized void clear() {
        current.clear();
        previous = Set.of();
    }
}
