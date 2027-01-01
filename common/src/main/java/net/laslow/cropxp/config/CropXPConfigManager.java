package net.laslow.cropxp.config;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.laslow.cropxp.CropXPCommon;

public final class CropXPConfigManager {
    private static final int MAX_WARNING_COUNT = 32;
    private static final int MAX_WARNING_CHARACTERS = 512;
    private static final int MAX_STATUS_CHARACTERS = 4_096;
    // The title-screen editor and the integrated server may have separate managers.
    private static final Object DISK_LOCK = new Object();
    private String loadedJson;
    private final Path path;
    private final CropConfigEnvironment environment;
    private final Consumer<String> warningLogger;
    private CropXPConfig current = new CropXPConfig();
    private long revision = 1L;
    private List<String> warnings = List.of();
    private String diskBlockReason;

    public CropXPConfigManager(Path path, CropConfigEnvironment environment, Consumer<String> warningLogger) {
        this.path = Objects.requireNonNull(path, "path");
        this.environment = Objects.requireNonNull(environment, "environment");
        this.warningLogger = Objects.requireNonNull(warningLogger, "warningLogger");
    }

    public synchronized void load() {
        synchronized (DISK_LOCK) {
            loadFromDisk();
        }
    }

    /** A manual reload must not silently replace a missing file with defaults. */
    public synchronized boolean reload() {
        synchronized (DISK_LOCK) {
            if (Files.notExists(path)) {
                rejectDiskFile("Missing cropxp.json. Restore the file before reloading.");
                return false;
            }
            readExistingFile();
            return diskBlockReason == null;
        }
    }

    public synchronized String diagnostics() {
        return "CropXP | " + (current.enabled ? "enabled" : "disabled")
            + " | XP " + current.xp.min + "-" + current.xp.max
            + " at " + java.math.BigDecimal.valueOf(current.chance).movePointRight(2).stripTrailingZeros().toPlainString() + "%"
            + " | break=" + current.awardOnBreak + ", right-click=" + current.awardOnRightClick
            + ", creative=" + current.allowCreative + ", auto-detect=" + current.automaticCropBlockDetection
            + " | overrides=" + current.crops.size() + ", warnings=" + warnings.size()
            + " | revision=" + revision + (diskBlockReason == null ? "" : " | last read failed, check server log");
    }

    private void loadFromDisk() {
        if (Files.notExists(path)) {
            CropXPConfig defaults = new CropXPConfig();
            Validation validation = validate(defaults);
            String json = CropXPConfigCodec.toJson(defaults);
            try {
                writeFile(path, json, false);
            } catch (IOException exception) {
                rejectDiskFile("Could not create configuration: " + safeMessage(exception));
                return;
            }
            loadedJson = json;
            current = defaults;
            revision++;
            warnings = validation.warnings();
            diskBlockReason = null;
            logWarnings(warnings);
            return;
        }

        readExistingFile();
    }

    private void readExistingFile() {
        try {
            long size = Files.size(path);
            if (size > CropXPCommon.MAX_CONFIG_BYTES) {
                rejectDiskFile("Configuration exceeds " + CropXPCommon.MAX_CONFIG_BYTES + " bytes.");
                return;
            }
            String json = Files.readString(path, StandardCharsets.UTF_8);
            CropXPConfig candidate = CropXPConfigCodec.parse(json);
            Validation validation = validate(candidate);
            if (!validation.errors().isEmpty()) {
                rejectDiskFile(summarize(validation.errors(), MAX_STATUS_CHARACTERS));
                return;
            }
            loadedJson = json;
            current = candidate;
            warnings = validation.warnings();
            diskBlockReason = null;
            revision++;
            logWarnings(warnings);
        } catch (IOException | RuntimeException exception) {
            rejectDiskFile(exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
        }
    }

    public synchronized Snapshot snapshot(boolean canEdit) {
        return new Snapshot(CropXPConfigCodec.toJson(current), revision, canEdit && diskBlockReason == null, warnings, diskBlockReason);
    }

    public synchronized CropXPConfig current() {
        return CropXPConfigCodec.copy(current);
    }

    /**
     * Returns the current immutable-in-practice runtime instance for hot gameplay paths.
     * Callers must never mutate the returned DTO.
     */
    public synchronized CropXPConfig currentView() {
        return current;
    }

    public synchronized UpdateResult applyUpdate(long expectedRevision, String json) {
        if (diskBlockReason != null) {
            return UpdateResult.failure(revision, "CropXP will not overwrite the invalid file: " + diskBlockReason);
        }
        if (expectedRevision != revision) {
            return UpdateResult.failure(revision, "Configuration changed on the server. Reopen the screen and try again.");
        }
        if (json == null || json.getBytes(StandardCharsets.UTF_8).length > CropXPCommon.MAX_CONFIG_BYTES) {
            return UpdateResult.failure(revision, "Configuration payload is empty or too large.");
        }

        CropXPConfig candidate;
        try {
            candidate = CropXPConfigCodec.parse(json);
        } catch (RuntimeException exception) {
            return UpdateResult.failure(revision, "Invalid JSON: " + safeMessage(exception));
        }
        Validation validation = validate(candidate);
        if (!validation.errors().isEmpty()) {
            return UpdateResult.failure(revision, summarize(validation.errors(), MAX_STATUS_CHARACTERS));
        }

        String canonicalJson = CropXPConfigCodec.toJson(candidate);
        try {
            synchronized (DISK_LOCK) {
                if (loadedJson == null || !Files.isRegularFile(path)
                    || Files.size(path) > CropXPCommon.MAX_CONFIG_BYTES
                    || !loadedJson.equals(Files.readString(path, StandardCharsets.UTF_8))) {
                    return UpdateResult.failure(revision, "Configuration changed on disk. Reopen the screen and try again.");
                }
                // Back up exactly the validated revision, never an unchecked external edit.
                writeFile(backupPath(), loadedJson, true);
                writeFile(path, canonicalJson, true);
                loadedJson = canonicalJson;
            }
        } catch (IOException exception) {
            return UpdateResult.failure(revision, "Could not save configuration: " + safeMessage(exception));
        }

        current = candidate;
        warnings = validation.warnings();
        revision++;
        logWarnings(warnings);
        return UpdateResult.success(revision, canonicalJson, warnings);
    }

    public Path path() {
        return path;
    }

    private Validation validate(CropXPConfig config) {
        List<String> errors = new ArrayList<>(CropXPConfigValidator.validate(config));
        if (errors.isEmpty() && CropXPConfigCodec.toJson(config).getBytes(StandardCharsets.UTF_8).length > CropXPCommon.MAX_CONFIG_BYTES) {
            errors.add("Canonical configuration exceeds " + CropXPCommon.MAX_CONFIG_BYTES + " bytes.");
        }
        List<String> environmentWarnings = new ArrayList<>();
        if (errors.isEmpty()) {
            CropConfigEnvironment.Inspection inspection = environment.inspect(config);
            errors.addAll(inspection.errors());
            environmentWarnings.addAll(inspection.warnings());
        }
        return new Validation(List.copyOf(errors), sanitizeWarnings(environmentWarnings));
    }

    private void rejectDiskFile(String reason) {
        diskBlockReason = reason == null || reason.isBlank()
            ? "Unknown configuration error."
            : truncate(reason, MAX_STATUS_CHARACTERS);
        warningLogger.accept("Leaving invalid CropXP configuration untouched at " + path + ": " + diskBlockReason);
    }

    private static void writeFile(Path path, String json, boolean replace) throws IOException {
        Path parent = path.toAbsolutePath().getParent();
        if (parent == null) {
            throw new IOException("Configuration path has no parent directory.");
        }
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "cropxp-", ".tmp");
        try {
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            if (!replace) {
                // Initial creation must never replace a file created concurrently.
                Files.move(temporary, path);
                return;
            }
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private Path backupPath() {
        return path.resolveSibling(path.getFileName() + ".bak");
    }

    private void logWarnings(List<String> warningMessages) {
        warningMessages.forEach(warningLogger);
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank()
            ? exception.getClass().getSimpleName()
            : truncate(message, MAX_STATUS_CHARACTERS);
    }

    private static List<String> sanitizeWarnings(List<String> warningMessages) {
        List<String> sanitized = new ArrayList<>();
        int count = Math.min(warningMessages.size(), MAX_WARNING_COUNT);
        for (int index = 0; index < count; index++) {
            sanitized.add(truncate(warningMessages.get(index), MAX_WARNING_CHARACTERS));
        }
        if (warningMessages.size() > count) {
            sanitized.add((warningMessages.size() - count) + " additional warning(s) omitted.");
        }
        return List.copyOf(sanitized);
    }

    private static String summarize(List<String> messages, int maximumCharacters) {
        StringBuilder summary = new StringBuilder();
        for (String message : messages) {
            if (!summary.isEmpty()) {
                summary.append(' ');
            }
            int remaining = maximumCharacters - summary.length();
            if (remaining <= 0) {
                break;
            }
            summary.append(truncate(message, remaining));
        }
        return truncate(summary.toString(), maximumCharacters);
    }

    private static String truncate(String value, int maximumCharacters) {
        return value.length() <= maximumCharacters ? value : value.substring(0, maximumCharacters);
    }

    private record Validation(List<String> errors, List<String> warnings) {
    }

    public record Snapshot(String json, long revision, boolean canEdit, List<String> warnings, String unavailableReason) {
        public Snapshot {
            warnings = List.copyOf(warnings);
        }
    }

    public record UpdateResult(boolean success, long revision, String json, String message, List<String> warnings) {
        public UpdateResult {
            warnings = List.copyOf(warnings);
        }

        public static UpdateResult success(long revision, String json, List<String> warnings) {
            return new UpdateResult(true, revision, json, "CropXP configuration saved.", warnings);
        }

        public static UpdateResult failure(long revision, String message) {
            return new UpdateResult(false, revision, null, message, List.of());
        }
    }
}
