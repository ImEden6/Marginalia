package com.mervyn.marginalia.editor;

import com.google.gson.JsonObject;
import com.mervyn.marginalia.editor.Field.Input;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.mervyn.marginalia.editor.Field.may;
import static com.mervyn.marginalia.editor.Field.must;
import static com.mervyn.marginalia.editor.Field.on;

public enum Piece {
    HEADING(false, false, must(Input.LINE, "text")),
    TEXT(false, false, must(Input.WORDS, "text")),
    IMAGE(true, true, must(Input.PICTURE, "texture"), may(Input.PICTURE, "coloured"), may(Input.LINE, "caption"), may(Input.QUEST, "quest"),
            may(Input.NUMBER, "width"), may(Input.NUMBER, "height"), on("taped"), may(Input.STACKED, "at")),
    ITEM(true, false, must(Input.ITEM, "item"), may(Input.LINE, "caption"), may(Input.QUEST, "quest"),
            may(Input.NUMBER, "width"), may(Input.NUMBER, "height"), on("taped"), may(Input.STACKED, "at")),
    ENTITY(true, false, must(Input.ENTITY, "entity"), may(Input.LINE, "caption"), may(Input.QUEST, "quest"), may(Input.NUMBER, "turn"),
            may(Input.NUMBER, "width"), may(Input.NUMBER, "height"), on("taped"), may(Input.STACKED, "at")),
    QUEST(false, false, must(Input.LINE, "title"), may(Input.ENTRIES, Entry.OBJECTIVES), may(Input.ENTRIES, Entry.REWARDS), may(Input.QUESTS, "requires"), must(Input.NAME, "name")),
    NOTE(true, false, may(Input.WORDS, "text"), may(Input.COLOUR, "colour"), may(Input.NOTE_PICTURE, "picture"), may(Input.NUMBER, "width"));

    private final boolean loose;
    private final boolean keepsShape;
    private final List<Field> fields;

    Piece(boolean loose, boolean keepsShape, Field... fields) {
        this.loose = loose;
        this.keepsShape = keepsShape;
        this.fields = List.of(fields);
    }

    public static Piece of(JsonObject widget) {
        String type = widget.get("type").getAsString();
        return Arrays.stream(values()).filter(piece -> piece.type().equals(type)).findFirst().orElseThrow();
    }

    public String type() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean isLoose() {
        return loose;
    }

    public boolean keepsShape() {
        return keepsShape;
    }

    public boolean canResize() {
        return fields.stream().anyMatch(field -> field.name().equals("height"));
    }

    public List<Field> fields() {
        return fields;
    }
}
