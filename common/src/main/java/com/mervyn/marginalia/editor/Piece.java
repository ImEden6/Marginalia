package com.mervyn.marginalia.editor;

import com.google.gson.JsonObject;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public enum Piece {
    HEADING(false, false, new Field("text", Input.LINE)),
    TEXT(false, false, new Field("text", Input.WORDS)),
    IMAGE(true, true, new Field("texture", Input.PICTURE), new Field("coloured", Input.PICTURE), new Field("caption", Input.LINE), new Field("quest", Input.QUEST),
            new Field("width", Input.NUMBER), new Field("height", Input.NUMBER), new Field("taped", Input.TAPED), new Field("at", Input.STACKED)),
    ITEM(true, false, new Field("item", Input.ITEM), new Field("caption", Input.LINE), new Field("quest", Input.QUEST),
            new Field("width", Input.NUMBER), new Field("height", Input.NUMBER), new Field("taped", Input.TAPED), new Field("at", Input.STACKED)),
    ENTITY(true, false, new Field("entity", Input.ENTITY), new Field("caption", Input.LINE), new Field("quest", Input.QUEST), new Field("turn", Input.NUMBER),
            new Field("width", Input.NUMBER), new Field("height", Input.NUMBER), new Field("taped", Input.TAPED), new Field("at", Input.STACKED)),
    QUEST(false, false, new Field("quest", Input.QUEST)),
    NOTE(true, false, new Field("text", Input.WORDS), new Field("colour", Input.COLOUR), new Field("picture", Input.NOTE_PICTURE), new Field("width", Input.NUMBER));

    public enum Input {
        LINE, WORDS, NUMBER, TAPED, STACKED, COLOUR, ITEM, ENTITY, PICTURE, NOTE_PICTURE, QUEST
    }

    public record Field(String name, Input input) {
    }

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
