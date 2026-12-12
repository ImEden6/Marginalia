package com.mervyn.marginalia.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.editor.Draft;
import com.mervyn.marginalia.editor.Piece;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class EditForm {

    public static final int WIDTH = 140;
    private static final Identifier PAPER = Constants.id("book/scrap");
    private static final Identifier LINE = Constants.id("edit/line");
    private static final int MARGIN = 12;
    private static final int INSIDE = WIDTH - 2 * MARGIN;
    private static final int LINE_HEIGHT = TextBlock.LINE_HEIGHT;
    private static final int ROW_GAP = 4;
    private static final int MOST_HINTS = 6;
    private static final int CHIP_GAP = 24;
    private static final int PINNED_HEIGHT = 60;

    private record Row(Piece.Field field, int y, int height) {
    }

    private final Font font;
    private final Draft draft;
    private final Draft.Place place;
    private final Piece piece;
    private Piece.Field active;
    private NoteField typing;
    private List<String> hints = List.of();
    private int scroll;

    public EditForm(Font font, Draft draft, Draft.Place place) {
        this.font = font;
        this.draft = draft;
        this.place = place;
        piece = Piece.of(draft.widget(place));
    }

    public boolean isTyping() {
        return active != null;
    }

    private static JsonArray corner() {
        JsonArray at = new JsonArray();
        at.add(Page.MARGIN);
        at.add(Page.MARGIN);
        return at;
    }

    private static boolean isWritten(Piece.Input input) {
        return switch (input) {
            case TAPED, STACKED, COLOUR -> false;
            default -> true;
        };
    }

    private static boolean isShort(Piece.Field field) {
        return field.input() == Piece.Input.NUMBER;
    }

    private String value(Piece.Field field) {
        JsonElement value = draft.widget(place).get(field.name());
        if (value == null) {
            return "";
        }
        if (value instanceof JsonObject object) {
            JsonElement inside = object.get(field.input() == Piece.Input.NOTE_PICTURE ? "texture" : "translate");
            return inside == null ? "" : inside.getAsString();
        }
        return value.getAsString();
    }

    private static Component label(Piece.Field field) {
        return Component.translatable("marginalia.edit.field." + field.name());
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        int y = MARGIN + LINE_HEIGHT + ROW_GAP;
        for (Piece.Field field : piece.fields()) {
            int height = switch (field.input()) {
                case TAPED, STACKED, NUMBER -> LINE_HEIGHT + 1;
                case COLOUR -> 16;
                default -> (1 + (field.equals(active) ? typing.getLineCount() : Math.max(1, font.split(Component.literal(value(field)), INSIDE).size()))) * LINE_HEIGHT;
            };
            rows.add(new Row(field, y, height));
            y += height + ROW_GAP;
        }
        return rows;
    }

    public int height() {
        Row last = rows().getLast();
        return last.y + last.height + MARGIN;
    }

    public void draw(PageCanvas canvas, int x, int y, int room, int mouseX, int mouseY) {
        int height = height();
        scroll = Math.clamp(scroll, 0, Math.max(0, height - room));
        canvas.sprite(PAPER, x, y, WIDTH, Math.min(height, room));
        canvas.clip(x, y + 4, x + WIDTH, y + Math.min(height, room) - 4);
        canvas.push();
        canvas.move(x, y - scroll);
        canvas.text(Component.translatable("marginalia.edit.piece." + piece.type()).withStyle(style -> style.withBold(true)).getVisualOrderText(), MARGIN, MARGIN - 2, Ink.ink().text());
        int insideX = mouseX - x;
        int insideY = mouseY - y + scroll;
        Row open = null;
        for (Row row : rows()) {
            drawRow(canvas, row, insideX, insideY);
            if (row.field.equals(active)) {
                open = row;
            }
        }
        canvas.pop();
        canvas.unclip();
        if (open != null && !hints.isEmpty()) {
            canvas.push();
            canvas.move(x, y - scroll);
            drawHints(canvas, open.y + open.height + 1, insideX, insideY);
            canvas.pop();
        }
    }

    private void drawRow(PageCanvas canvas, Row row, int mouseX, int mouseY) {
        boolean hovered = contains(row, mouseX, mouseY);
        switch (row.field.input()) {
            case TAPED, STACKED -> {
                Marks.box(canvas, MARGIN, row.y);
                Marks.tick(canvas, MARGIN, row.y, isTicked(row.field) ? 1 : 0);
                canvas.text(label(row.field).getVisualOrderText(), MARGIN + 16, row.y + 1, hovered ? Ink.ink().link() : Ink.ink().text());
            }
            case COLOUR -> {
                String chosen = value(row.field).isEmpty() ? Note.COLOURS.getFirst() : value(row.field);
                for (int i = 0; i < Note.COLOURS.size(); i++) {
                    String colour = Note.COLOURS.get(i);
                    canvas.sprite(Paper.chip(colour), MARGIN + i * CHIP_GAP, row.y - (colour.equals(chosen) ? 3 : 0), 20, 16);
                }
            }
            default -> {
                canvas.text(label(row.field).getVisualOrderText(), MARGIN, row.y, Ink.ink().faded());
                int left = isShort(row.field) ? WIDTH / 2 : MARGIN;
                int top = isShort(row.field) ? row.y : row.y + LINE_HEIGHT;
                canvas.sprite(LINE, left, row.y + row.height - 1, WIDTH - MARGIN - left, 1);
                if (row.field.equals(active)) {
                    canvas.push();
                    canvas.move(left, top);
                    typing.draw(canvas, true);
                    canvas.pop();
                } else {
                    List<FormattedCharSequence> lines = font.split(Component.literal(value(row.field)), INSIDE);
                    for (int i = 0; i < lines.size(); i++) {
                        canvas.text(lines.get(i), left, top + i * LINE_HEIGHT, hovered ? Ink.ink().link() : Ink.ink().text());
                    }
                }
            }
        }
        if (hovered) {
            if (isWritten(row.field.input())) {
                canvas.textCursor();
            } else {
                canvas.handCursor();
            }
        }
    }

    private void drawHints(PageCanvas canvas, int y, int mouseX, int mouseY) {
        canvas.sprite(PAPER, MARGIN - 6, y, INSIDE + 12, hints.size() * LINE_HEIGHT + 10);
        for (int i = 0; i < hints.size(); i++) {
            String hint = hints.get(i);
            String shown = font.width(hint) <= INSIDE ? hint : "..." + font.plainSubstrByWidth(hint, INSIDE - font.width("..."), true);
            boolean hovered = hintAt(y, mouseX, mouseY) == i;
            canvas.text(Component.literal(shown).getVisualOrderText(), MARGIN, y + 5 + i * LINE_HEIGHT, hovered ? Ink.ink().link() : Ink.ink().text());
            if (hovered) {
                canvas.handCursor();
            }
        }
    }

    private int hintAt(int y, int mouseX, int mouseY) {
        int line = Math.floorDiv(mouseY - y - 5, LINE_HEIGHT);
        return mouseX >= MARGIN - 6 && mouseX < WIDTH - MARGIN + 6 && line >= 0 && line < hints.size() ? line : -1;
    }

    private static boolean contains(Row row, int x, int y) {
        return x >= MARGIN && x < WIDTH - MARGIN && y >= row.y && y < row.y + row.height;
    }

    private boolean isTicked(Piece.Field field) {
        JsonElement value = draft.widget(place).get(field.name());
        return field.input() == Piece.Input.STACKED ? value == null : value == null || value.getAsBoolean();
    }

    public boolean contains(int x, int y, int room) {
        return x >= 0 && x < WIDTH && y >= 0 && y < Math.min(height(), room);
    }

    public boolean isOverHints(int x, int y) {
        return rows().stream().anyMatch(row -> row.field.equals(active) && hintAt(row.y + row.height + 1, x, y + scroll) >= 0);
    }

    public void scroll(double amount) {
        scroll -= (int) (amount * LINE_HEIGHT);
    }

    public void click(int x, int mouseY, boolean shift) {
        int y = mouseY + scroll;
        for (Row row : rows()) {
            if (row.field.equals(active)) {
                int hint = hintAt(row.y + row.height + 1, x, y);
                if (hint >= 0) {
                    choose(hints.get(hint));
                    return;
                }
            }
        }
        Row clicked = rows().stream().filter(row -> contains(row, x, y)).findFirst().orElse(null);
        if (clicked == null) {
            finish();
            return;
        }
        Piece.Field field = clicked.field;
        if (!isWritten(field.input())) {
            finish();
        }
        switch (field.input()) {
            case TAPED -> draft.set(place, field.name(), isTicked(field) ? new JsonPrimitive(false) : null);
            case STACKED -> draft.set(place, field.name(), isTicked(field) ? corner() : null);
            case COLOUR -> draft.set(place, field.name(), new JsonPrimitive(Note.COLOURS.get(Math.clamp((x - MARGIN) / CHIP_GAP, 0, Note.COLOURS.size() - 1))));
            default -> {
                if (!field.equals(active)) {
                    write(field);
                }
                seek(clicked, x, y, shift);
            }
        }
    }

    public void drag(int x, int mouseY) {
        rows().stream().filter(row -> row.field.equals(active)).forEach(row -> seek(row, x, mouseY + scroll, true));
    }

    private void seek(Row row, int x, int y, boolean selecting) {
        typing.seek(x - (isShort(row.field) ? WIDTH / 2 : MARGIN), y - row.y - (isShort(row.field) ? 0 : LINE_HEIGHT), selecting);
    }

    public void writeFirst() {
        if (isWritten(piece.fields().getFirst().input())) {
            write(piece.fields().getFirst());
            typing.selectAll();
        }
    }

    private void write(Piece.Field field) {
        finish();
        active = field;
        typing = new NoteField(font, INSIDE, value(field));
        hint();
    }

    public void finish() {
        active = null;
        typing = null;
        hints = List.of();
        draft.endStep();
    }

    private void hint() {
        String typed = typing.value();
        Stream<String> all = switch (active.input()) {
            case ITEM -> BuiltInRegistries.ITEM.keySet().stream().map(Identifier::toString);
            case ENTITY -> BuiltInRegistries.ENTITY_TYPE.stream().filter(EntityType::canSummon).map(type -> BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            case PICTURE, NOTE_PICTURE -> Pictures.all().stream();
            case QUEST -> draft.quests().stream();
            default -> Stream.empty();
        };
        hints = all.filter(id -> id.contains(typed) && !id.equals(typed))
                .sorted(Comparator.comparing((String id) -> !id.substring(id.indexOf(':') + 1).startsWith(typed)).thenComparing(Comparator.naturalOrder()))
                .limit(MOST_HINTS).toList();
    }

    private void choose(String hint) {
        Piece.Field field = active;
        store(field, hint);
        if (field.input() == Piece.Input.PICTURE && field.name().equals("texture")) {
            JsonElement height = draft.widget(place).get("height");
            boolean isNumber = height instanceof JsonPrimitive primitive && primitive.isNumber();
            Pictures.Size size = size(hint, Spot.TEXT_WIDTH, isNumber ? height.getAsInt() : Page.HEIGHT);
            draft.set(place, "width", new JsonPrimitive(size.width()));
            draft.set(place, "height", new JsonPrimitive(size.height()));
        }
        finish();
    }

    private static Pictures.Size size(String texture, int width, int height) {
        try {
            return Pictures.size(Identifier.parse(texture)).fitInto(width, height);
        } catch (Exception e) {
            Constants.LOG.error("Could not measure {}", texture, e);
            return new Pictures.Size(width, height);
        }
    }

    private void store(Piece.Field field, String text) {
        JsonElement before = draft.widget(place).get(field.name());
        draft.set(place, field.name(), switch (field.input()) {
            case NUMBER -> text.isEmpty() ? null : text.matches("-?\\d{1,6}") ? new JsonPrimitive(Integer.parseInt(text)) : new JsonPrimitive(text);
            case NOTE_PICTURE -> {
                if (text.isEmpty()) {
                    yield null;
                }
                Pictures.Size size = Pictures.all().contains(text) ? size(text, Note.WIDEST - 2 * Note.SIDE, PINNED_HEIGHT) : new Pictures.Size(PINNED_HEIGHT, PINNED_HEIGHT);
                JsonObject picture = new JsonObject();
                picture.addProperty("texture", text);
                picture.addProperty("width", size.width());
                picture.addProperty("height", size.height());
                yield picture;
            }
            case LINE, WORDS -> {
                if (before instanceof JsonObject) {
                    JsonObject translated = new JsonObject();
                    translated.addProperty("translate", text);
                    yield translated;
                }
                yield text.isEmpty() && piece.isLoose() ? null : new JsonPrimitive(text);
            }
            default -> text.isEmpty() && field != piece.fields().getFirst() ? null : new JsonPrimitive(text);
        });
    }

    public void key(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE -> finish();
            case InputConstants.KEY_TAB -> {
                List<Piece.Field> written = piece.fields().stream().filter(field -> isWritten(field.input())).toList();
                write(written.get(Math.floorMod(written.indexOf(active) + (event.hasShiftDown() ? -1 : 1), written.size())));
                typing.selectAll();
            }
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                if (active.input() == Piece.Input.WORDS) {
                    type("\n");
                } else {
                    finish();
                }
            }
            default -> {
                String before = typing.value();
                typing.keyPressed(event);
                typed(before);
            }
        }
    }

    public void type(CharacterEvent event) {
        if (event.isAllowedChatCharacter()) {
            type(event.codepointAsString());
        }
    }

    private void type(String text) {
        String before = typing.value();
        typing.insertText(text);
        typed(before);
    }

    private void typed(String before) {
        if (!typing.value().equals(before)) {
            store(active, typing.value());
            hint();
        }
    }
}
