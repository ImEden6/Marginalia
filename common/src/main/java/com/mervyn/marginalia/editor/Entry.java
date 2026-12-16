package com.mervyn.marginalia.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.editor.Field.Input;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.mervyn.marginalia.editor.Field.may;
import static com.mervyn.marginalia.editor.Field.must;
import static com.mervyn.marginalia.editor.Field.off;

public enum Entry {
    BRING(Entry.OBJECTIVES, "marginalia:item", "{\"item\": \"minecraft:oak_log\"}",
            must(Input.ITEM_OR_TAG, "item"), may(Input.NUMBER, "count"), off("consume"), may(Input.LINE, "label")),
    TICK_OFF(Entry.OBJECTIVES, "marginalia:checkmark", "{}",
            must(Input.LINE, "label")),
    STATISTIC(Entry.OBJECTIVES, "marginalia:stat", "{\"stat\": \"minecraft:custom\", \"of\": \"minecraft:jump\", \"count\": 10}",
            must(Input.STAT_KIND, "stat"), must(Input.STAT, "of"), may(Input.NUMBER, "count"), off("count_earlier"), may(Input.LINE, "label"), may(Input.ITEM, "icon")),
    ADVANCEMENT(Entry.OBJECTIVES, "marginalia:advancement", "{\"advancement\": \"minecraft:story/mine_stone\"}",
            must(Input.ADVANCEMENT, "advancement"), must(Input.LINE, "label"), may(Input.ITEM, "icon")),
    PLACE(Entry.OBJECTIVES, "marginalia:location", "{\"location\": {\"dimension\": \"minecraft:the_nether\"}}",
            must(Input.LINE, "label"), may(Input.DIMENSION, "location", "dimension"), may(Input.BIOMES, "location", "biomes"), may(Input.STRUCTURES, "location", "structures"),
            may(Input.NUMBER, "location", "position", "y", "min"), may(Input.NUMBER, "location", "position", "y", "max"), may(Input.ITEM, "icon")),
    GIFT(Entry.REWARDS, "marginalia:item", "{\"item\": \"minecraft:bread\"}",
            must(Input.ITEM, "item"), may(Input.NUMBER, "count")),
    EXPERIENCE(Entry.REWARDS, "marginalia:experience", "{\"points\": 10}",
            may(Input.NUMBER, "points"), may(Input.NUMBER, "levels")),
    COMMAND(Entry.REWARDS, "marginalia:command", "{\"command\": \"effect give @s minecraft:speed 30\"}",
            must(Input.LINE, "label"), must(Input.LINE, "command"), may(Input.ITEM, "icon")),
    LOOT(Entry.REWARDS, "marginalia:loot_table", "{\"loot_table\": \"minecraft:chests/simple_dungeon\"}",
            must(Input.LOOT_TABLE, "loot_table"), may(Input.LINE, "label"), may(Input.ITEM, "icon"));

    public static final String OBJECTIVES = "objectives";
    public static final String REWARDS = "rewards";

    private final String list;
    private final String type;
    private final String start;
    private final List<Field> fields;

    Entry(String list, String type, String start, Field... fields) {
        this.list = list;
        this.type = type;
        this.start = start;
        this.fields = List.of(fields);
    }

    public static List<Entry> in(String list) {
        return Arrays.stream(values()).filter(entry -> entry.list.equals(list)).toList();
    }

    public static Entry of(String list, JsonObject json) {
        String type = json.get("type").getAsString();
        return in(list).stream().filter(entry -> entry.type.equals(type)).findFirst().orElseThrow();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String list() {
        return list;
    }

    public List<Field> fields() {
        return fields;
    }

    public JsonObject fresh(String label) {
        JsonObject json = new JsonObject();
        json.addProperty("type", type);
        JsonParser.parseString(start).getAsJsonObject().asMap().forEach(json::add);
        if (fields.stream().anyMatch(field -> field.needed() && field.name().equals("label"))) {
            json.addProperty("label", label);
        }
        return json;
    }
}
