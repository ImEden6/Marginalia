package com.mervyn.marginalia.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.List;

public record Field(Input input, boolean needed, List<String> path, JsonPrimitive on, JsonPrimitive off, String label) {

    public enum Input {
        LINE, WORDS, NUMBER, COLOUR, NAME,
        TICK, STACKED, DYE, PATCH_PLACE,
        ITEM, ITEM_OR_TAG, ENTITY, PICTURE, NOTE_PICTURE,
        QUEST, QUESTS, ENTRIES, CHAPTER, CHAPTERS,
        STAT_KIND, STAT, ADVANCEMENT, DIMENSION, BIOMES, STRUCTURES, LOOT_TABLE;

        public boolean isWritten() {
            return switch (this) {
                case TICK, STACKED, COLOUR, DYE, PATCH_PLACE, ENTRIES, CHAPTERS -> false;
                default -> true;
            };
        }

        public boolean isList() {
            return this == QUESTS || this == BIOMES || this == STRUCTURES;
        }
    }

    static Field must(Input input, String... path) {
        return new Field(input, true, List.of(path), null, null, path[path.length - 1]);
    }

    static Field may(Input input, String... path) {
        return new Field(input, false, List.of(path), null, null, path[path.length - 1]);
    }

    static Field tick(JsonPrimitive on, JsonPrimitive off, String... path) {
        return new Field(Input.TICK, false, List.of(path), on, off, path[path.length - 1]);
    }

    static Field on(String... path) {
        return tick(null, new JsonPrimitive(false), path);
    }

    static Field off(String... path) {
        return tick(new JsonPrimitive(true), null, path);
    }

    Field labelled(String label) {
        return new Field(input, needed, path, on, off, label);
    }

    public boolean isTicked(JsonElement value) {
        return on == null ? !off.equals(value) : on.equals(value);
    }

    public String name() {
        return path.getLast();
    }
}
