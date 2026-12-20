package com.mervyn.marginalia.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mervyn.marginalia.editor.Field.Input;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static com.mervyn.marginalia.editor.Field.may;
import static com.mervyn.marginalia.editor.Field.must;
import static com.mervyn.marginalia.editor.Field.off;
import static com.mervyn.marginalia.editor.Field.on;
import static com.mervyn.marginalia.editor.Field.tick;

public enum Piece {
    HEADING(false, false, must(Input.LINE, "text")),
    TEXT(false, false, must(Input.WORDS, "text")),
    IMAGE(true, true, must(Input.PICTURE, "texture"), may(Input.PICTURE, "coloured"), may(Input.LINE, "caption"), may(Input.QUEST, "quest"),
            may(Input.NUMBER, "width"), may(Input.NUMBER, "height"), on("taped"), may(Input.STACKED, "at")),
    ITEM(true, false, must(Input.ITEM, "item"), may(Input.LINE, "caption"), may(Input.QUEST, "quest"),
            may(Input.NUMBER, "width"), may(Input.NUMBER, "height"), on("taped"), may(Input.STACKED, "at")),
    ENTITY(true, false, must(Input.ENTITY, "entity"), may(Input.LINE, "caption"), may(Input.QUEST, "quest"), may(Input.NUMBER, "turn"),
            may(Input.NUMBER, "width"), may(Input.NUMBER, "height"), on("taped"), may(Input.STACKED, "at")),
    QUEST(false, false, must(Input.LINE, "title"), may(Input.ENTRIES, Entry.OBJECTIVES), may(Input.ENTRIES, Entry.REWARDS), may(Input.QUESTS, "requires"),
            may(Input.NUMBER, "requires_count").when(needs(2).or(quest -> quest.has("requires_count"))), off("early_progress").when(needs(1)),
            tick(new JsonPrimitive("until_unlocked"), null, "hidden").labelled("until_unlocked").when(needs(1)), tick(new JsonPrimitive("until_complete"), null, "hidden").labelled("until_complete"),
            off("optional"), off("repeatable"), may(Input.NUMBER, "cooldown").when(quest -> new JsonPrimitive(true).equals(quest.get("repeatable"))), must(Input.NAME, "name")),
    NOTE(true, false, may(Input.WORDS, "text"), may(Input.COLOUR, "colour"), may(Input.NOTE_PICTURE, "picture"), may(Input.NUMBER, "width"));

    private final boolean loose;
    private final boolean keepsShape;
    private final List<Field> fields;

    Piece(boolean loose, boolean keepsShape, Field... fields) {
        this.loose = loose;
        this.keepsShape = keepsShape;
        this.fields = List.of(fields);
    }

    private static Predicate<JsonObject> needs(int quests) {
        return quest -> quest.get("requires") instanceof JsonArray requires && requires.size() >= quests;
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
