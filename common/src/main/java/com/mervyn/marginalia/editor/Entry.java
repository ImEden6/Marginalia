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
    BRING(List.of(Entry.OBJECTIVES), "marginalia:item", "{\"item\": \"minecraft:oak_log\"}",
            must(Input.ITEM_OR_TAG, "item"), may(Input.NUMBER, "count"), off("consume"), may(Input.LINE, "label")),
    TICK_OFF(List.of(Entry.OBJECTIVES), "marginalia:checkmark", "{}",
            must(Input.LINE, "label")),
    STATISTIC(List.of(Entry.OBJECTIVES), "marginalia:stat", "{\"stat\": \"minecraft:custom\", \"of\": \"minecraft:jump\", \"count\": 10}",
            must(Input.STAT_KIND, "stat"), must(Input.STAT, "of"), may(Input.NUMBER, "count"), off("count_earlier"), may(Input.LINE, "label"), may(Input.ITEM, "icon")),
    ADVANCEMENT(List.of(Entry.OBJECTIVES), "marginalia:advancement", "{\"advancement\": \"minecraft:story/mine_stone\"}",
            must(Input.ADVANCEMENT, "advancement"), must(Input.LINE, "label"), may(Input.ITEM, "icon")),
    PLACE(List.of(Entry.OBJECTIVES), "marginalia:location", "{\"location\": {\"dimension\": \"minecraft:the_nether\"}}",
            must(Input.LINE, "label"), may(Input.DIMENSION, "location", "dimension"), may(Input.BIOMES, "location", "biomes"), may(Input.STRUCTURES, "location", "structures"),
            may(Input.NUMBER, "location", "position", "y", "min"), may(Input.NUMBER, "location", "position", "y", "max"), may(Input.ITEM, "icon")),
    LOOK_AT(List.of(Entry.OBJECTIVES), "marginalia:look_at", "{\"block\": \"minecraft:beacon\"}",
            may(Input.BLOCK_OR_TAG, "block").insteadOf("entity"), may(Input.ENTITY_OR_TAG, "entity").labelled("looked_at_entity").insteadOf("block"),
            may(Input.NUMBER, "distance"), may(Input.LINE, "label").labelled("tag_label"), may(Input.ITEM, "icon")),
    ENOUGH_EXPERIENCE(List.of(Entry.OBJECTIVES), "marginalia:experience", "{\"levels\": 5}",
            may(Input.NUMBER, "levels").labelled("enough_levels").insteadOf("points"), may(Input.NUMBER, "points").labelled("enough_points").insteadOf("levels"),
            off("consume").labelled("spend"), may(Input.LINE, "label"), may(Input.ITEM, "icon")),
    PLAYER_TAG(List.of(Entry.OBJECTIVES), "marginalia:tag", "{\"tag\": \"stage_one\"}",
            must(Input.LINE, "tag"), must(Input.LINE, "label"), may(Input.ITEM, "icon")),
    FLUID(List.of(Entry.OBJECTIVES), "marginalia:fluid", "{\"fluid\": \"minecraft:lava\", \"amount\": 1000}",
            must(Input.FLUID_OR_TAG, "fluid"), must(Input.NUMBER, "amount").labelled("millibuckets"), may(Input.LINE, "label").labelled("tag_label"), may(Input.ITEM, "icon")),
    ENERGY(List.of(Entry.OBJECTIVES), "marginalia:energy", "{\"amount\": 10000}",
            must(Input.NUMBER, "amount").labelled("energy"), may(Input.LINE, "label"), may(Input.ITEM, "icon")),
    GIFT(List.of(Entry.REWARDS, Entry.OPTIONS), "marginalia:item", "{\"item\": \"minecraft:bread\"}",
            must(Input.ITEM, "item"), may(Input.NUMBER, "count")),
    EXPERIENCE(List.of(Entry.REWARDS, Entry.OPTIONS), "marginalia:experience", "{\"points\": 10}",
            may(Input.NUMBER, "points"), may(Input.NUMBER, "levels")),
    COMMAND(List.of(Entry.REWARDS, Entry.OPTIONS), "marginalia:command", "{\"command\": \"effect give @s minecraft:speed 30\"}",
            must(Input.LINE, "label"), must(Input.LINE, "command"), may(Input.ITEM, "icon")),
    LOOT(List.of(Entry.REWARDS, Entry.OPTIONS), "marginalia:loot_table", "{\"loot_table\": \"minecraft:chests/simple_dungeon\"}",
            must(Input.LOOT_TABLE, "loot_table"), may(Input.LINE, "label"), may(Input.ITEM, "icon")),
    CHOICE(List.of(Entry.REWARDS), "marginalia:choice", """
            {"options": {
              "bread": {"type": "marginalia:item", "item": "minecraft:bread"},
              "apple": {"type": "marginalia:item", "item": "minecraft:apple"}
            }}""",
            must(Input.ENTRIES, Entry.OPTIONS), may(Input.LINE, "label").labelled("choice_label"));

    public static final String OBJECTIVES = "objectives";
    public static final String REWARDS = "rewards";
    public static final String OPTIONS = "options";

    private final List<String> lists;
    private final String type;
    private final String start;
    private final List<Field> fields;

    Entry(List<String> lists, String type, String start, Field... fields) {
        this.lists = lists;
        this.type = type;
        this.start = start;
        this.fields = List.of(fields);
    }

    public static List<Entry> in(String list) {
        return Arrays.stream(values()).filter(entry -> entry.lists.contains(list)).toList();
    }

    public static Entry of(String list, JsonObject json) {
        String type = json.get("type").getAsString();
        return in(list).stream().filter(entry -> entry.type.equals(type)).findFirst().orElseThrow();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public List<String> lists() {
        return lists;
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
