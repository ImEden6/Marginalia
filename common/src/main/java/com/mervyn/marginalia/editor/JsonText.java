package com.mervyn.marginalia.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.List;
import java.util.stream.StreamSupport;

public class JsonText {

    private static final int LONGEST_LINE = 240;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();

    public static String write(JsonObject json) {
        StringBuilder text = new StringBuilder();
        spread(text, json, "");
        return text.append('\n').toString();
    }

    private static void write(StringBuilder text, JsonElement json, String indent) {
        String line = line(json);
        if (json.isJsonPrimitive() || json.isJsonNull() || isEmpty(json) || isSimple(json) && indent.length() + line.length() <= LONGEST_LINE) {
            text.append(line);
        } else {
            spread(text, json, indent);
        }
    }

    private static void spread(StringBuilder text, JsonElement json, String indent) {
        String deeper = indent + "  ";
        text.append(json.isJsonObject() ? '{' : '[');
        String comma = "\n";
        if (json instanceof JsonObject object) {
            for (String key : object.keySet()) {
                text.append(comma).append(deeper).append(line(new JsonPrimitive(key))).append(": ");
                write(text, object.get(key), deeper);
                comma = ",\n";
            }
        } else {
            for (JsonElement element : json.getAsJsonArray()) {
                text.append(comma).append(deeper);
                write(text, element, deeper);
                comma = ",\n";
            }
        }
        text.append('\n').append(indent).append(json.isJsonObject() ? '}' : ']');
    }

    private static boolean isEmpty(JsonElement json) {
        return json instanceof JsonObject object ? object.isEmpty() : json instanceof JsonArray array && array.isEmpty();
    }

    private static boolean isSimple(JsonElement json) {
        return switch (json) {
            case JsonObject object -> object.has("type") || object.asMap().values().stream().noneMatch(value -> value.isJsonObject() || !isSimple(value));
            case JsonArray array -> array.asList().stream().noneMatch(JsonElement::isJsonObject);
            default -> true;
        };
    }

    private static String line(JsonElement json) {
        if (isEmpty(json)) {
            return json.isJsonObject() ? "{}" : "[]";
        }
        return switch (json) {
            case JsonObject object -> "{ " + String.join(", ", object.entrySet().stream()
                    .map(entry -> GSON.toJson(entry.getKey()) + ": " + line(entry.getValue())).toList()) + " }";
            case JsonArray array -> "[" + String.join(", ", lines(array)) + "]";
            default -> GSON.toJson(json);
        };
    }

    private static List<String> lines(JsonArray array) {
        return StreamSupport.stream(array.spliterator(), false).map(JsonText::line).toList();
    }
}
