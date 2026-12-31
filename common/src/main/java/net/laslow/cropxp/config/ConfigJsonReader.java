package net.laslow.cropxp.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;

/** Check the wire and disk schema before Gson can coerce types or discard duplicate keys. */
final class ConfigJsonReader {
    private enum Type { CONFIG, RANGE, CROPS, OVERRIDE, STATE, BOOLEAN, INTEGER, NUMBER, STRING }

    private ConfigJsonReader() {}

    static JsonObject read(String json, boolean overridesOnly) {
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            JsonObject result = object(reader, overridesOnly ? Type.CROPS : Type.CONFIG);
            require(reader, JsonToken.END_DOCUMENT);
            return result;
        } catch (IOException | NumberFormatException exception) {
            throw new JsonParseException("Invalid configuration: " + exception.getMessage(), exception);
        }
    }

    private static JsonObject object(JsonReader reader, Type type) throws IOException {
        require(reader, JsonToken.BEGIN_OBJECT);
        reader.beginObject();
        JsonObject result = new JsonObject();
        while (reader.hasNext()) {
            String name = reader.nextName();
            if (result.has(name)) {
                throw new JsonParseException("Duplicate field at " + reader.getPath());
            }
            Type field = fieldType(type, name);
            if (field == null) {
                throw new JsonParseException("Unknown field at " + reader.getPath());
            }
            if (type == Type.OVERRIDE && reader.peek() == JsonToken.NULL) {
                reader.nextNull();
                result.add(name, null);
                continue;
            }
            switch (field) {
                case BOOLEAN -> {
                    require(reader, JsonToken.BOOLEAN);
                    result.addProperty(name, reader.nextBoolean());
                }
                case INTEGER -> {
                    require(reader, JsonToken.NUMBER);
                    result.addProperty(name, reader.nextInt());
                }
                case NUMBER -> {
                    require(reader, JsonToken.NUMBER);
                    result.addProperty(name, reader.nextDouble());
                }
                case STRING -> {
                    require(reader, JsonToken.STRING);
                    result.addProperty(name, reader.nextString());
                }
                default -> result.add(name, object(reader, field));
            }
        }
        reader.endObject();
        return result;
    }

    private static void require(JsonReader reader, JsonToken expected) throws IOException {
        if (reader.peek() != expected) {
            throw new JsonParseException("Expected " + expected + " at " + reader.getPath());
        }
    }

    private static Type fieldType(Type type, String key) {
        return switch (type) {
            case CONFIG -> switch (key) {
                case "schemaVersion" -> Type.INTEGER;
                case "xp" -> Type.RANGE;
                case "chance" -> Type.NUMBER;
                case "enabled", "allowCreative", "awardOnBreak", "awardOnRightClick",
                    "automaticCropBlockDetection" -> Type.BOOLEAN;
                case "crops" -> Type.CROPS;
                default -> null;
            };
            case RANGE -> key.equals("min") || key.equals("max") ? Type.INTEGER : null;
            case CROPS -> Type.OVERRIDE;
            case OVERRIDE -> switch (key) {
                case "enabled" -> Type.BOOLEAN;
                case "xpMin", "xpMax" -> Type.INTEGER;
                case "chance" -> Type.NUMBER;
                case "matureState" -> Type.STATE;
                default -> null;
            };
            case STATE -> Type.STRING;
            default -> throw new IllegalStateException("Expected an object");
        };
    }
}
