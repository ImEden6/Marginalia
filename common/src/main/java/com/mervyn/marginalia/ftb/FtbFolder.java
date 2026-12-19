package com.mervyn.marginalia.ftb;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public record FtbFolder(JsonObject data, List<JsonObject> chapters, Map<String, JsonObject> tables, Map<String, JsonElement> texts) {

    private static final String USUAL_LANGUAGE = "en_us";

    public static FtbFolder read(Path folder) throws IOException {
        JsonObject data = new JsonObject();
        List<String> groups = new ArrayList<>();
        List<JsonObject> chapters = new ArrayList<>();
        Map<String, JsonObject> tables = new HashMap<>();
        Map<String, JsonObject> languages = new HashMap<>();
        groups.add("");
        List<Path> files;
        try (Stream<Path> found = Files.walk(folder)) {
            files = found.filter(file -> name(file).endsWith(".snbt") || name(file).endsWith(".json5")).sorted().toList();
        }
        for (Path file : files) {
            Path inside = folder.relativize(file);
            String plain = name(file).substring(0, name(file).lastIndexOf('.'));
            if (inside.getNameCount() == 1) {
                if (plain.equals("data")) {
                    data = parse(file);
                } else if (plain.equals("chapter_groups")) {
                    LooseJson.objects(parse(file), "chapter_groups").forEach(group -> groups.add(LooseJson.string(group, "id")));
                }
                continue;
            }
            switch (inside.getName(0).toString()) {
                case "chapters" -> {
                    JsonObject chapter = parse(file);
                    if (!chapter.has("filename")) {
                        chapter.addProperty("filename", plain);
                    }
                    chapters.add(chapter);
                }
                case "reward_tables" -> {
                    JsonObject table = parse(file);
                    tables.put(LooseJson.string(table, "id"), table);
                }
                case "lang" -> {
                    String language = inside.getNameCount() == 2 ? plain : inside.getName(1).toString();
                    JsonObject lines = languages.computeIfAbsent(language, name -> new JsonObject());
                    parse(file).entrySet().forEach(line -> lines.add(line.getKey(), line.getValue()));
                }
                default -> {
                }
            }
        }
        chapters.sort(Comparator.<JsonObject>comparingInt(chapter -> groups.indexOf(LooseJson.string(chapter, "group")))
                .thenComparingDouble(chapter -> LooseJson.number(chapter, "order_index", 0)));
        String language = LooseJson.string(data, "fallback_locale");
        return new FtbFolder(data, chapters, tables, languages.getOrDefault(languages.containsKey(language) ? language : USUAL_LANGUAGE, new JsonObject()).asMap());
    }

    private static String name(Path file) {
        return file.getFileName().toString();
    }

    private static JsonObject parse(Path file) throws IOException {
        try {
            return LooseJson.read(Files.readString(file));
        } catch (IllegalArgumentException e) {
            throw new IOException(name(file) + ": " + e.getMessage());
        }
    }

    public List<String> lines(String kind, JsonObject thing, String field, String translated) {
        List<String> inside = LooseJson.strings(thing.get(field));
        return inside.isEmpty() ? LooseJson.strings(texts.get(kind + "." + LooseJson.string(thing, "id") + "." + translated)) : inside;
    }

    public String title(String kind, JsonObject thing) {
        return String.join(" ", lines(kind, thing, "title", "title"));
    }

    public JsonObject table(JsonObject reward) {
        String id = LooseJson.string(reward, "table_id");
        JsonObject table = tables.get(id.matches("-?\\d{1,19}") ? String.format("%016X", Long.parseLong(id)) : id);
        return table == null && reward.get("table_data") instanceof JsonObject inside ? inside : table;
    }
}
