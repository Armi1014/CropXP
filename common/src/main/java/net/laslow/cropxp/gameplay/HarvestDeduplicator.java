package net.laslow.cropxp.gameplay;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class HarvestDeduplicator {
    private final Map<String, Long> lastAwards = new HashMap<>();

    public synchronized boolean claim(String key, long gameTime) {
        Long previous = lastAwards.get(key);
        if (previous != null && gameTime >= previous && gameTime - previous <= 1L) {
            return false;
        }
        lastAwards.put(key, gameTime);
        if (lastAwards.size() > 256) {
            Iterator<Map.Entry<String, Long>> iterator = lastAwards.entrySet().iterator();
            while (iterator.hasNext()) {
                long recordedTime = iterator.next().getValue();
                if (recordedTime > gameTime || gameTime - recordedTime > 20L) {
                    iterator.remove();
                }
            }
        }
        return true;
    }

    public synchronized void clear() {
        lastAwards.clear();
    }
}
