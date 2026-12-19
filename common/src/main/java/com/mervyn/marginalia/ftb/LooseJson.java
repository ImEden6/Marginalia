package com.mervyn.marginalia.ftb;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.internal.LazilyParsedNumber;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

public class LooseJson {

    private static final Pattern NUMBER = Pattern.compile("([-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?)[bBsSlLfFdD]?");
    private static final String SEPARATORS = "{}[]:=,;\"'";

    private final String text;
    private int at;

    private LooseJson(String text) {
        this.text = text;
    }

    public static JsonObject read(String text) {
        LooseJson reader = new LooseJson(text.startsWith("\uFEFF") ? text.substring(1) : text);
        JsonElement value = reader.value();
        reader.skip();
        if (reader.at < reader.text.length() || !value.isJsonObject()) {
            throw reader.broken();
        }
        return value.getAsJsonObject();
    }

    private IllegalArgumentException broken() {
        return new IllegalArgumentException("can't read line " + (text.substring(0, Math.min(at, text.length())).lines().count()));
    }

    private char peek() {
        skip();
        if (at >= text.length()) {
            throw broken();
        }
        return text.charAt(at);
    }

    private void skip() {
        while (at < text.length()) {
            if (Character.isWhitespace(text.charAt(at))) {
                at++;
            } else if (text.charAt(at) == '#' || text.startsWith("//", at)) {
                at = end("\n");
            } else if (text.startsWith("/*", at)) {
                at = Math.min(text.length(), end("*/") + 2);
            } else {
                return;
            }
        }
    }

    private int end(String marker) {
        int found = text.indexOf(marker, at);
        return found < 0 ? text.length() : found;
    }

    private JsonElement value() {
        return switch (peek()) {
            case '{' -> object();
            case '[' -> array();
            case '"', '\'' -> new JsonPrimitive(quoted());
            default -> word(bare());
        };
    }

    private JsonObject object() {
        JsonObject object = new JsonObject();
        at++;
        while (more('}')) {
            String key = peek() == '"' || peek() == '\'' ? quoted() : bare();
            if (peek() != ':' && peek() != '=') {
                throw broken();
            }
            at++;
            object.add(key, value());
        }
        return object;
    }

    private JsonArray array() {
        JsonArray array = new JsonArray();
        at++;
        if (at + 1 < text.length() && text.charAt(at + 1) == ';') {
            at += 2;
        }
        while (more(']')) {
            array.add(value());
        }
        return array;
    }

    private boolean more(char close) {
        while (peek() == ',') {
            at++;
        }
        if (peek() != close) {
            return true;
        }
        at++;
        return false;
    }

    private String bare() {
        int start = at;
        while (at < text.length() && !Character.isWhitespace(text.charAt(at)) && SEPARATORS.indexOf(text.charAt(at)) < 0) {
            at++;
        }
        if (at == start) {
            throw broken();
        }
        return text.substring(start, at);
    }

    private static JsonPrimitive word(String word) {
        Matcher number = NUMBER.matcher(word);
        if (number.matches()) {
            return new JsonPrimitive(new LazilyParsedNumber(number.group(1)));
        }
        return word.equals("true") || word.equals("false") ? new JsonPrimitive(word.equals("true")) : new JsonPrimitive(word);
    }

    private String quoted() {
        char quote = text.charAt(at++);
        StringBuilder read = new StringBuilder();
        while (at < text.length() && text.charAt(at) != quote) {
            char c = text.charAt(at++);
            read.append(c == '\\' && at < text.length() ? escaped(text.charAt(at++)) : c);
        }
        if (at++ >= text.length()) {
            throw broken();
        }
        return read.toString();
    }

    private String escaped(char c) {
        return switch (c) {
            case 'n' -> "\n";
            case 't' -> "\t";
            case 'r', '\n' -> "";
            case 'u' -> {
                if (at + 4 > text.length()) {
                    throw broken();
                }
                at += 4;
                yield String.valueOf((char) Integer.parseInt(text, at - 4, at, 16));
            }
            default -> String.valueOf(c);
        };
    }

    public static String string(JsonObject object, String key) {
        return object.get(key) instanceof JsonPrimitive value ? value.getAsString() : "";
    }

    public static double number(JsonObject object, String key, double otherwise) {
        return object.get(key) instanceof JsonPrimitive value && value.isNumber() ? value.getAsDouble() : otherwise;
    }

    public static boolean flag(JsonObject object, String key, boolean otherwise) {
        return !(object.get(key) instanceof JsonPrimitive value) ? otherwise
                : value.isNumber() ? value.getAsDouble() != 0
                : value.getAsString().equals("true") || !value.getAsString().equals("false") && otherwise;
    }

    public static JsonObject object(JsonObject object, String key) {
        return object.get(key) instanceof JsonObject value ? value : new JsonObject();
    }

    public static List<JsonObject> objects(JsonObject object, String key) {
        return object.get(key) instanceof JsonArray array
                ? StreamSupport.stream(array.spliterator(), false).filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject).toList()
                : List.of();
    }

    public static List<String> strings(JsonElement value) {
        return switch (value) {
            case JsonArray array -> StreamSupport.stream(array.spliterator(), false).filter(JsonElement::isJsonPrimitive).map(JsonElement::getAsString).toList();
            case JsonPrimitive text -> List.of(text.getAsString());
            case null, default -> List.of();
        };
    }
}
