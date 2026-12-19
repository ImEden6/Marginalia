package com.mervyn.marginalia.ftb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Markup;
import com.mervyn.marginalia.core.Spot;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

public class PageFiller {

    public static final int ROOM = 151;
    private static final int LINE_HEIGHT = 10;
    private static final int GAP = 6;
    private static final int RULE = 6;
    private static final int SCRAP_HEIGHT = 9;
    private static final int SKETCH_SIZE = 48;
    private static final int GUESSED_LINES = 4;

    private static class Side {

        private final JsonArray widgets = new JsonArray();
        private int room = ROOM;

        int free() {
            return widgets.isEmpty() ? room : room - GAP;
        }

        void add(JsonObject widget, int height) {
            room = free() - height;
            widgets.add(widget);
        }
    }

    private final List<Side> sides = new ArrayList<>(List.of(new Side(), new Side()));
    private final JsonObject quest = new JsonObject();
    private int current;

    public PageFiller(String quest, int questHeight) {
        this.quest.addProperty("type", "quest");
        this.quest.addProperty("quest", quest);
        sides.get(1).room -= questHeight + GAP;
    }

    public static JsonObject text(String type, Line line) {
        JsonObject widget = new JsonObject();
        widget.addProperty("type", type);
        put(widget, "text", line);
        return widget;
    }

    public static void put(JsonObject json, String field, Line line) {
        if (line.translate()) {
            JsonObject key = new JsonObject();
            key.addProperty("translate", line.text());
            json.add(field, key);
        } else {
            json.addProperty(field, line.text());
        }
    }

    public static int height(String text, boolean bold, int width) {
        return TextSize.lines(text, bold, width) * LINE_HEIGHT;
    }

    private Side side() {
        while (current >= sides.size()) {
            sides.add(new Side());
        }
        return sides.get(current);
    }

    private void place(JsonObject widget, int height) {
        while (side().free() < height && !(side().widgets.isEmpty() && side().room == ROOM)) {
            current++;
        }
        side().add(widget, height);
    }

    public void heading(Line title, String shown) {
        place(text("heading", title), height(shown, true, Spot.TEXT_WIDTH) - 1 + RULE);
    }

    public void add(Words.Piece piece) {
        switch (piece) {
            case Words.Piece.Text(List<Markup.Run> runs) -> write(runs);
            case Words.Piece.Key(String key) -> place(text("text", new Line(key, true)), GUESSED_LINES * LINE_HEIGHT);
            case Words.Piece.Picture picture -> {
                JsonObject widget = new JsonObject();
                widget.addProperty("type", "image");
                widget.addProperty("texture", picture.texture());
                widget.addProperty("width", picture.width());
                widget.addProperty("height", picture.height());
                place(widget, picture.height() + SCRAP_HEIGHT);
            }
            case Words.Piece.Break nothing -> current++;
        }
    }

    public void write(List<Markup.Run> runs) {
        List<List<Markup.Run>> lines = TextSize.lines(runs, Spot.TEXT_WIDTH);
        int done = 0;
        while (done < lines.size()) {
            int fits = (side().free() + 1) / LINE_HEIGHT;
            if (fits <= 0) {
                current++;
                continue;
            }
            int until = Math.min(lines.size(), done + fits);
            List<Markup.Run> shown = new ArrayList<>();
            lines.subList(done, until).forEach(line -> line.forEach(run -> Words.append(shown, run.text(), run.bold(), run.italic())));
            side().add(text("text", new Line(Markup.write(shown).stripTrailing(), false)), (until - done) * LINE_HEIGHT - 1);
            done = until;
        }
    }

    public void sketch(String item) {
        if (sides.getFirst().free() >= SKETCH_SIZE + SCRAP_HEIGHT) {
            JsonObject widget = new JsonObject();
            widget.addProperty("type", "item");
            widget.addProperty("item", item);
            widget.addProperty("width", SKETCH_SIZE);
            widget.addProperty("height", SKETCH_SIZE);
            sides.getFirst().add(widget, SKETCH_SIZE + SCRAP_HEIGHT);
        }
    }

    public List<JsonObject> spreads(UnaryOperator<String> names, String name) {
        sides.get(1).widgets.add(quest);
        List<JsonObject> spreads = new ArrayList<>();
        for (int i = 0; i < sides.size(); i += 2) {
            JsonObject spread = new JsonObject();
            spread.addProperty("id", names.apply(name));
            spread.add("left", sides.get(i).widgets);
            spread.add("right", i + 1 < sides.size() ? sides.get(i + 1).widgets : new JsonArray());
            spreads.add(spread);
        }
        return spreads;
    }
}
