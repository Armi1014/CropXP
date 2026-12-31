package net.laslow.cropxp.config;

import com.google.gson.JsonParseException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.laslow.cropxp.CropXPCommon;

public final class ConfigEditorModel {
    private final long revision;
    private final boolean canEdit;
    private final String unavailableReason;
    private CropXPConfig draft;
    private String originalJson;

    private ConfigEditorModel(long revision, boolean canEdit, String unavailableReason, CropXPConfig draft, String originalJson) {
        this.revision = revision;
        this.canEdit = canEdit;
        this.unavailableReason = unavailableReason;
        this.draft = draft;
        this.originalJson = originalJson;
    }

    public static ConfigEditorModel fromSnapshot(CropXPConfigManager.Snapshot snapshot) {
        CropXPConfig config;
        try {
            config = CropXPConfigCodec.parse(snapshot.json());
        } catch (JsonParseException exception) {
            throw new IllegalArgumentException("Invalid server configuration: " + exception.getMessage(), exception);
        }
        List<String> errors = CropXPConfigValidator.validate(config);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Invalid server configuration: " + String.join(" ", errors));
        }
        return new ConfigEditorModel(snapshot.revision(), snapshot.canEdit(), snapshot.unavailableReason(), config, snapshot.json());
    }

    public static ConfigEditorModel unavailable(String reason) {
        CropXPConfig defaults = new CropXPConfig();
        return new ConfigEditorModel(0L, false, reason, defaults, CropXPConfigCodec.toJson(defaults));
    }

    public CropXPConfig draft() {
        return draft;
    }

    public long revision() {
        return revision;
    }

    public boolean canEdit() {
        return canEdit && unavailableReason == null;
    }

    public String unavailableReason() {
        return unavailableReason;
    }

    public String overridesJson() {
        return CropXPConfigCodec.compactOverrides(draft.crops);
    }

    /** Validate against unsaved numeric fields without modifying the editor's draft. */
    public static List<String> validateOverrides(String json, Integer minimum, Integer maximum) {
        if (minimum == null || maximum == null) {
            return List.of("Enter both XP limits.");
        }
        var preview = new CropXPConfig();
        preview.xp = new CropXPConfig.XpRange(minimum, maximum);
        return replaceOverrides(preview, json);
    }

    public List<String> replaceOverrides(String json) {
        return replaceOverrides(draft, json);
    }

    private static List<String> replaceOverrides(CropXPConfig draft, String json) {
        try {
            draft.crops = CropXPConfigCodec.parseOverrides(json);
            return CropXPConfigValidator.validate(draft);
        } catch (RuntimeException exception) {
            return List.of("Invalid crop override JSON: " + exception.getMessage());
        }
    }

    public List<String> validate() {
        return CropXPConfigValidator.validate(draft);
    }

    public String canonicalJson() {
        List<String> errors = validate();
        if (!errors.isEmpty()) {
            throw new IllegalStateException(String.join(" ", errors));
        }
        String json = CropXPConfigCodec.toJson(draft);
        if (json.getBytes(StandardCharsets.UTF_8).length > CropXPCommon.MAX_CONFIG_BYTES) {
            throw new IllegalStateException("Configuration exceeds " + CropXPCommon.MAX_CONFIG_BYTES + " bytes.");
        }
        return json;
    }

    public boolean isDirty() {
        return !CropXPConfigCodec.toJson(draft).equals(CropXPConfigCodec.toJson(CropXPConfigCodec.parse(originalJson)));
    }
}
