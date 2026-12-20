package com.mervyn.marginalia.editor;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.List;
import java.util.function.Predicate;

public record Field(Input input, boolean needed, List<String> path, JsonPrimitive on, JsonPrimitive off, String label, List<String> insteadOf, Predicate<JsonObject> when) {

    public enum Input {
        LINE, WORDS, NUMBER, COLOUR, NAME,
        TICK, STACKED, DYE, PATCH_PLACE,
        ITEM, ITEM_OR_TAG, BLOCK_OR_TAG, ENTITY, ENTITY_OR_TAG, FLUID_OR_TAG, PICTURE, NOTE_PICTURE,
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

    private Field(Input input, boolean needed, List<String> path, JsonPrimitive on, JsonPrimitive off) {
        this(input, needed, path, on, off, path.getLast(), List.of(), json -> true);
    }

    static Field must(Input input, String... path) {
        return new Field(input, true, List.of(path), null, null);
    }

    static Field may(Input input, String... path) {
        return new Field(input, false, List.of(path), null, null);
    }

    static Field tick(JsonPrimitive on, JsonPrimitive off, String... path) {
        return new Field(Input.TICK, false, List.of(path), on, off);
    }

    static Field on(String... path) {
        return tick(null, new JsonPrimitive(false), path);
    }

    static Field off(String... path) {
        return tick(new JsonPrimitive(true), null, path);
    }

    Field labelled(String label) {
        return new Field(input, needed, path, on, off, label, insteadOf, when);
    }

    Field insteadOf(String... other) {
        return new Field(input, needed, path, on, off, label, List.of(other), when);
    }

    Field when(Predicate<JsonObject> when) {
        return new Field(input, needed, path, on, off, label, insteadOf, when);
    }

    public boolean applies(JsonObject json) {
        return when.test(json);
    }

    public boolean isTicked(JsonElement value) {
        return on == null ? !off.equals(value) : on.equals(value);
    }

    public String name() {
        return path.getLast();
    }
}
