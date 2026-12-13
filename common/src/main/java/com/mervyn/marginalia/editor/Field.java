package com.mervyn.marginalia.editor;

import java.util.List;

public record Field(Input input, boolean needed, List<String> path) {

    public enum Input {
        LINE, WORDS, NUMBER, COLOUR, NAME,
        TAPED, STACKED, TICKED,
        ITEM, ITEM_OR_TAG, ENTITY, PICTURE, NOTE_PICTURE,
        QUEST, QUESTS, ENTRIES,
        STAT_KIND, STAT, ADVANCEMENT, DIMENSION, BIOMES, STRUCTURES, LOOT_TABLE;

        public boolean isWritten() {
            return switch (this) {
                case TAPED, STACKED, TICKED, COLOUR, ENTRIES -> false;
                default -> true;
            };
        }

        public boolean isList() {
            return this == QUESTS || this == BIOMES || this == STRUCTURES;
        }
    }

    static Field must(Input input, String... path) {
        return new Field(input, true, List.of(path));
    }

    static Field may(Input input, String... path) {
        return new Field(input, false, List.of(path));
    }

    public String name() {
        return path.getLast();
    }
}
