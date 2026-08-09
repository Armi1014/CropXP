package net.laslow.cropxp.neoforge.network;

import java.nio.charset.StandardCharsets;
import java.util.List;
import net.laslow.cropxp.config.CropXPConfigManager;

public final class NeoForgePayloads {
    private static final int MAX_MESSAGE_BYTES = 8_000;

    private NeoForgePayloads() {
    }

    public static ConfigSnapshotPayload snapshotPayload(CropXPConfigManager.Snapshot snapshot) {
        return new ConfigSnapshotPayload(
            snapshot.revision(),
            snapshot.canEdit(),
            snapshot.json(),
            limited(join(snapshot.warnings())),
            limited(valueOrEmpty(snapshot.unavailableReason()))
        );
    }

    public static ConfigResultPayload resultPayload(CropXPConfigManager.UpdateResult result) {
        return new ConfigResultPayload(
            result.success(),
            result.revision(),
            valueOrEmpty(result.json()),
            limited(valueOrEmpty(result.message())),
            limited(join(result.warnings()))
        );
    }

    private static String join(List<String> messages) {
        return String.join("\n", messages);
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String limited(String value) {
        if (value.getBytes(StandardCharsets.UTF_8).length <= MAX_MESSAGE_BYTES) {
            return value;
        }

        String suffix = "\n...";
        StringBuilder result = new StringBuilder(Math.min(value.length(), MAX_MESSAGE_BYTES));
        int byteCount = suffix.getBytes(StandardCharsets.UTF_8).length;
        for (int offset = 0; offset < value.length();) {
            int codePoint = value.codePointAt(offset);
            String next = new String(Character.toChars(codePoint));
            int nextBytes = next.getBytes(StandardCharsets.UTF_8).length;
            if (byteCount + nextBytes > MAX_MESSAGE_BYTES) {
                break;
            }
            result.append(next);
            byteCount += nextBytes;
            offset += Character.charCount(codePoint);
        }
        return result.append(suffix).toString();
    }
}
