package com.mervyn.marginalia.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

public record Annotations(List<Note> notes, Map<String, PageRef> ribbons, Map<String, Spot> moved) {

    public static final Annotations EMPTY = new Annotations(List.of(), Map.of(), Map.of());
    public static final List<String> RIBBONS = List.of("red", "orange", "yellow", "green", "cyan", "blue", "purple", "black");
    public static final int MOST_NOTES = 32;

    public Note note(int id) {
        return notes.stream().filter(note -> note.id() == id).findFirst().orElse(null);
    }

    public Annotations apply(Edit edit, String writer, String name) {
        return switch (edit) {
            case Edit.Stick(int id, String colour, PageRef page, boolean right, Spot spot) -> {
                if (notes.size() >= MOST_NOTES || note(id) != null || !Note.COLOURS.contains(colour)) {
                    yield this;
                }
                List<Note> all = new ArrayList<>(notes);
                all.add(new Note(id, writer, name, colour, "", page, right, spot.on(right, Note.WIDTH, Note.HEIGHT)));
                yield with(all);
            }
            case Edit.Write(int id, String colour, String text) -> text.length() > Note.LONGEST || !Note.COLOURS.contains(colour)
                    ? this : change(id, note -> note.writer().equals(writer) ? note.write(colour, text) : note);
            case Edit.Move(int id, PageRef page, boolean right, Spot spot) ->
                    change(id, note -> note.writer().equals(writer) || page.equals(note.page()) && right == note.right() ? note.move(page, right, spot) : note);
            case Edit.Peel(int id) -> with(notes.stream().filter(note -> note.id() != id || !note.writer().equals(writer)).toList());
            case Edit.Slide(String printed, Spot spot) -> {
                Map<String, Spot> all = new HashMap<>(moved);
                all.put(printed, new Spot(Math.clamp(spot.x(), -Spot.OVERHANG, Spot.PAGE_WIDTH), Math.clamp(spot.y(), 0, Spot.PAGE_HEIGHT)));
                yield new Annotations(notes, ribbons, Map.copyOf(all));
            }
            case Edit.Mark(String ribbon, PageRef page) -> RIBBONS.contains(ribbon) ? mark(ribbon, page) : this;
            case Edit.Unmark(String ribbon) -> mark(ribbon, null);
        };
    }

    private Annotations with(List<Note> notes) {
        return new Annotations(List.copyOf(notes), ribbons, moved);
    }

    private Annotations change(int id, UnaryOperator<Note> change) {
        Note before = note(id);
        if (before == null || change.apply(before).equals(before)) {
            return this;
        }
        List<Note> all = new ArrayList<>(notes);
        all.remove(before);
        all.add(change.apply(before));
        return with(all);
    }

    private Annotations mark(String ribbon, PageRef page) {
        Map<String, PageRef> all = new HashMap<>(ribbons);
        if (page == null) {
            all.remove(ribbon);
        } else {
            all.put(ribbon, page);
        }
        return new Annotations(notes, Map.copyOf(all), moved);
    }
}
