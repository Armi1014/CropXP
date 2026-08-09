package net.laslow.cropxp.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CropXPConfigCodec {
    private static final Gson GSON = new GsonBuilder()
        .disableHtmlEscaping()
        .setPrettyPrinting()
        .create();
    private static final Type OVERRIDES_TYPE = new TypeToken<LinkedHashMap<String, CropXPConfig.CropOverride>>() {
    }.getType();

    private CropXPConfigCodec() {
    }

    public static CropXPConfig parse(String json) throws JsonParseException {
        JsonElement root = JsonParser.parseString(json);
        if (!root.isJsonObject()) {
            throw new JsonParseException("The CropXP configuration root must be a JSON object.");
        }
        CropXPConfig config = GSON.fromJson(root, CropXPConfig.class);
        if (config == null) {
            throw new JsonParseException("The CropXP configuration is empty.");
        }
        return config;
    }

    public static String toJson(CropXPConfig config) {
        return GSON.toJson(config);
    }

    public static CropXPConfig copy(CropXPConfig config) {
        return parse(toJson(config));
    }

    public static String overridesToJson(Map<String, CropXPConfig.CropOverride> overrides) {
        return GSON.toJson(overrides == null ? Map.of() : overrides);
    }

    public static Map<String, CropXPConfig.CropOverride> parseOverrides(String json) throws JsonParseException {
        JsonElement root = JsonParser.parseString(json);
        if (!root.isJsonObject()) {
            throw new JsonParseException("Crop overrides must be a JSON object keyed by block ID.");
        }
        Map<String, CropXPConfig.CropOverride> result = GSON.fromJson(root, OVERRIDES_TYPE);
        return result == null ? new LinkedHashMap<>() : new LinkedHashMap<>(result);
    }

    public static String compactOverrides(Map<String, CropXPConfig.CropOverride> overrides) {
        JsonObject object = GSON.toJsonTree(overrides == null ? Map.of() : overrides).getAsJsonObject();
        return object.toString();
    }
}
