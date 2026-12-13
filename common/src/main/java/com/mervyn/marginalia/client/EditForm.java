package com.mervyn.marginalia.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.editor.Draft;
import com.mervyn.marginalia.editor.Entry;
import com.mervyn.marginalia.editor.Field;
import com.mervyn.marginalia.editor.Piece;
import com.mervyn.marginalia.quest.GivenReward;
import com.mervyn.marginalia.quest.TrackedObjective;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class EditForm {

    public static final int WIDTH = 140;
    private static final Identifier PAPER = Constants.id("book/scrap");
    private static final Identifier LINE = Constants.id("edit/line");
    public static final int MARGIN = 12;
    public static final int EDGE = 9;
    private static final int INSIDE = WIDTH - 2 * MARGIN;
    private static final int LINE_HEIGHT = TextBlock.LINE_HEIGHT;
    public static final int ROW_GAP = 4;
    private static final int MOST_HINTS = 6;
    private static final int CHIP_GAP = 24;
    private static final int PINNED_HEIGHT = 60;
    public static final int ICON = 16;
    public static final int ENTRY_HEIGHT = 18;
    public static final int TITLE_BUTTON_Y = MARGIN - 6;

    private enum TitleButton {
        BACK(EDGE), RAISE(WIDTH - EDGE - 2 * ICON), TAKE_OFF(WIDTH - EDGE - ICON);

        final int x;
        final Identifier icon = Constants.id("edit/" + name().toLowerCase(Locale.ROOT));
        final Component label = Component.translatable("marginalia.edit." + name().toLowerCase(Locale.ROOT));

        TitleButton(int x) {
            this.x = x;
        }
    }

    private record Row(Field field, int y, int height) {
    }

    private final Font font;
    private final Draft draft;
    private final String chapter;
    private final Draft.Place place;
    private final EditForm parent;
    private final Component title;
    private final List<Field> fields;
    private List<String> path;
    private JsonObject readFrom;
    private Quest quest;
    private Field active;
    private NoteField typing;
    private List<String> hints = List.of();
    private int scroll;
    private boolean dragging;

    private EditForm(Font font, Draft draft, String chapter, Draft.Place place, EditForm parent, Component title, List<Field> fields, List<String> path) {
        this.font = font;
        this.draft = draft;
        this.chapter = chapter;
        this.place = place;
        this.parent = parent;
        this.title = title;
        this.fields = fields;
        this.path = path;
    }

    public static EditForm of(Font font, Draft draft, String chapter, Draft.Place place) {
        Piece piece = Piece.of(draft.widget(place));
        return new EditForm(font, draft, chapter, place, null, Component.translatable("marginalia.edit.piece." + piece.type()), piece.fields(), draft.settings(place));
    }

    private EditForm open(Entry entry, String name) {
        finish();
        return new EditForm(font, draft, chapter, place, this, label(entry), entry.fields(), Draft.join(path, entry.list(), name));
    }

    public EditForm parent() {
        return parent;
    }

    private List<String> list() {
        return path.subList(0, path.size() - 1);
    }

    public EditForm removeEntry() {
        finish();
        draft.remove(list(), path.getLast());
        return parent;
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

    private static boolean isShort(Field field) {
        return field.input() == Field.Input.NUMBER;
    }

    private JsonElement json(Field field) {
        return draft.get(Draft.join(path, field.path().toArray(String[]::new)));
    }

    private String value(Field field) {
        if (field.input() == Field.Input.NAME) {
            return path.getLast();
        }
        return switch (json(field)) {
            case JsonObject object -> {
                JsonElement inside = object.get(field.input() == Field.Input.NOTE_PICTURE ? "texture" : "translate");
                yield inside == null ? "" : inside.getAsString();
            }
            case JsonArray array -> array.asList().stream().map(JsonElement::getAsString).collect(Collectors.joining("\n"));
            case null -> "";
            case JsonElement value -> value.getAsString();
        };
    }

    private Quest quest() {
        if (draft.json() != readFrom) {
            readFrom = draft.json();
            try {
                quest = BookCodecs.quest(draft.get(path).getAsJsonObject());
            } catch (RuntimeException e) {
                Constants.LOG.debug("Still showing the quest as it was: {}", e.getMessage());
            }
        }
        return quest;
    }

    private static Component label(Entry entry) {
        return Component.translatable("marginalia.edit.entry." + entry.id());
    }

    private static Identifier icon(Entry entry) {
        return Constants.id("edit/" + entry.id());
    }

    private Set<String> entries(Field field) {
        return draft.names(Draft.join(path, field.name()));
    }

    private Entry entry(Field field, String name) {
        return Entry.of(field.name(), draft.get(Draft.join(path, field.name(), name)).getAsJsonObject());
    }

    private static Component label(Field field) {
        return Component.translatable("marginalia.edit.field." + field.name());
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        int y = MARGIN + LINE_HEIGHT + ROW_GAP;
        for (Field field : fields) {
            int height = switch (field.input()) {
                case TAPED, STACKED, TICKED, NUMBER -> LINE_HEIGHT + 1;
                case ENTRIES -> LINE_HEIGHT + (entries(field).size() + 1) * ENTRY_HEIGHT;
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
        int insideX = mouseX - x;
        int insideY = mouseY - y + scroll;
        drawTitle(canvas, insideX, insideY);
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

    private void drawTitle(PageCanvas canvas, int mouseX, int mouseY) {
        int left = parent == null ? MARGIN : EDGE + ICON;
        int right = parent == null ? WIDTH - MARGIN : TitleButton.RAISE.x + 4;
        canvas.text(font.split(title.copy().withStyle(style -> style.withBold(true)), right - left).getFirst(), left, MARGIN - 2, Ink.ink().text());
        if (parent == null) {
            return;
        }
        TitleButton hovered = titleButtonAt(mouseX, mouseY);
        for (TitleButton button : TitleButton.values()) {
            boolean usable = canUse(button);
            canvas.sprite(button.icon, button.x, TITLE_BUTTON_Y - (button == hovered && usable ? 1 : 0), ICON, ICON, usable ? 1 : EditScreen.OUT_OF_USE);
        }
        if (hovered != null) {
            canvas.tooltip(hovered.label);
            if (canUse(hovered)) {
                canvas.handCursor();
            }
        }
    }

    private boolean canUse(TitleButton button) {
        return button != TitleButton.RAISE || !draft.names(list()).iterator().next().equals(path.getLast());
    }

    private TitleButton titleButtonAt(int x, int y) {
        return parent == null || y < TITLE_BUTTON_Y || y >= TITLE_BUTTON_Y + ICON ? null
                : Arrays.stream(TitleButton.values()).filter(button -> x >= button.x && x < button.x + ICON).findFirst().orElse(null);
    }

    private EditForm use(TitleButton button) {
        finish();
        if (!canUse(button)) {
            return this;
        }
        return switch (button) {
            case BACK -> parent;
            case RAISE -> {
                draft.raise(list(), path.getLast());
                yield this;
            }
            case TAKE_OFF -> removeEntry();
        };
    }

    private void drawEntries(PageCanvas canvas, Row row, int mouseX, int mouseY) {
        canvas.text(label(row.field).getVisualOrderText(), MARGIN, row.y, Ink.ink().faded());
        int y = row.y + LINE_HEIGHT;
        for (String name : entries(row.field)) {
            boolean hovered = contains(row, mouseX, mouseY) && mouseY >= y && mouseY < y + ENTRY_HEIGHT;
            drawEntry(canvas, row.field, name, y, hovered);
            y += ENTRY_HEIGHT;
        }
        List<Entry> kinds = Entry.in(row.field.name());
        Entry hovered = kindAt(row, mouseX, mouseY);
        canvas.text(Component.translatable("marginalia.edit.add").getVisualOrderText(), MARGIN, y + 4, Ink.ink().faded());
        for (int i = 0; i < kinds.size(); i++) {
            canvas.sprite(icon(kinds.get(i)), kindX(kinds.size(), i), y - (kinds.get(i) == hovered ? 1 : 0), ICON, ICON);
        }
        if (hovered != null) {
            canvas.handCursor();
            canvas.tooltip(label(hovered));
        }
    }

    private void drawEntry(PageCanvas canvas, Field field, String name, int y, boolean hovered) {
        Entry entry = entry(field, name);
        ItemStack picture = ItemStack.EMPTY;
        Component text = label(entry);
        Quest shown = quest();
        if (shown != null && shown.objectives().get(name) instanceof TrackedObjective objective && entry.list().equals(Entry.OBJECTIVES)) {
            picture = objective.pictures().stream().findFirst().orElse(ItemStack.EMPTY);
            text = objective.label().map(TextBlock::styled).orElse(objective.name().getString().isEmpty() ? picture.getHoverName() : objective.name());
        } else if (shown != null && shown.rewards().get(name) instanceof GivenReward reward && entry.list().equals(Entry.REWARDS)) {
            picture = reward.picture();
            text = reward.describe().orElse(picture.getHoverName());
        }
        if (picture.isEmpty()) {
            canvas.sprite(icon(entry), MARGIN, y, ICON, ICON);
        } else {
            canvas.item(picture, MARGIN, y);
            canvas.count(picture, MARGIN, y);
        }
        int room = INSIDE - ENTRY_HEIGHT;
        boolean fits = font.width(text) <= room;
        List<FormattedCharSequence> lines = font.split(text, fits ? room : room - font.width("..."));
        if (!lines.isEmpty()) {
            FormattedCharSequence line = fits ? lines.getFirst() : FormattedCharSequence.composite(lines.getFirst(), FormattedCharSequence.forward("...", Style.EMPTY));
            canvas.text(line, MARGIN + ENTRY_HEIGHT, y + 4, hovered ? Ink.ink().link() : Ink.ink().text());
        }
        if (hovered) {
            canvas.handCursor();
        }
    }

    private static int kindX(int count, int index) {
        return WIDTH - MARGIN - (count - index) * ENTRY_HEIGHT;
    }

    private Entry kindAt(Row row, int x, int y) {
        List<Entry> kinds = Entry.in(row.field.name());
        int index = Math.floorDiv(x - kindX(kinds.size(), 0), ENTRY_HEIGHT);
        return y >= row.y + row.height - ENTRY_HEIGHT && y < row.y + row.height && index >= 0 && index < kinds.size() ? kinds.get(index) : null;
    }

    private EditForm clickEntries(Row row, int x, int y) {
        finish();
        Entry kind = kindAt(row, x, y);
        if (kind != null) {
            String name = draft.freeName(Draft.join(path, kind.list()), kind.id());
            draft.add(path, kind.list(), name, kind.fresh(Component.translatable("marginalia.edit.new.entry").getString()));
            EditForm form = open(kind, name);
            form.writeFirst();
            return form;
        }
        int index = Math.floorDiv(y - row.y - LINE_HEIGHT, ENTRY_HEIGHT);
        return entries(row.field).stream().skip(Math.max(0, index)).findFirst().filter(name -> index >= 0)
                .map(name -> open(entry(row.field, name), name)).orElse(this);
    }

    private void drawRow(PageCanvas canvas, Row row, int mouseX, int mouseY) {
        boolean hovered = contains(row, mouseX, mouseY);
        switch (row.field.input()) {
            case ENTRIES -> drawEntries(canvas, row, mouseX, mouseY);
            case TAPED, STACKED, TICKED -> {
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
        if (hovered && row.field.input() != Field.Input.ENTRIES) {
            String help = "marginalia.edit.help." + row.field.name();
            boolean onLabel = !row.field.input().isWritten() || mouseY < row.y + LINE_HEIGHT;
            if (onLabel && !row.field.equals(active) && Language.getInstance().has(help)) {
                canvas.tooltip(Component.translatable(help));
            }
            if (row.field.input().isWritten()) {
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

    private boolean isTicked(Field field) {
        JsonElement value = json(field);
        return switch (field.input()) {
            case STACKED -> value == null;
            case TICKED -> value != null && value.getAsBoolean();
            default -> value == null || value.getAsBoolean();
        };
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

    public EditForm click(int x, int mouseY, boolean shift) {
        dragging = false;
        int y = mouseY + scroll;
        for (Row row : rows()) {
            if (row.field.equals(active)) {
                int hint = hintAt(row.y + row.height + 1, x, y);
                if (hint >= 0) {
                    choose(hints.get(hint));
                    return this;
                }
            }
        }
        TitleButton button = titleButtonAt(x, y);
        if (button != null) {
            return use(button);
        }
        Row clicked = rows().stream().filter(row -> contains(row, x, y)).findFirst().orElse(null);
        if (clicked == null) {
            finish();
            return this;
        }
        Field field = clicked.field;
        if (!field.input().isWritten()) {
            finish();
        }
        switch (field.input()) {
            case ENTRIES -> {
                return clickEntries(clicked, x, y);
            }
            case TAPED -> draft.set(path, field.path(), isTicked(field) ? new JsonPrimitive(false) : null);
            case TICKED -> draft.set(path, field.path(), isTicked(field) ? null : new JsonPrimitive(true));
            case STACKED -> draft.set(path, field.path(), isTicked(field) ? corner() : null);
            case COLOUR -> draft.set(path, field.path(), new JsonPrimitive(Note.COLOURS.get(Math.clamp((x - MARGIN) / CHIP_GAP, 0, Note.COLOURS.size() - 1))));
            default -> {
                if (!field.equals(active)) {
                    write(field);
                }
                seek(clicked, x, y, shift);
                hint();
                dragging = true;
            }
        }
        return this;
    }

    public void drag(int x, int mouseY) {
        if (dragging) {
            rows().stream().filter(row -> row.field.equals(active)).forEach(row -> seek(row, x, mouseY + scroll, true));
            hint();
        }
    }

    private void seek(Row row, int x, int y, boolean selecting) {
        typing.seek(x - (isShort(row.field) ? WIDTH / 2 : MARGIN), y - row.y - (isShort(row.field) ? 0 : LINE_HEIGHT), selecting);
    }

    public void writeFirst() {
        if (fields.getFirst().input().isWritten()) {
            write(fields.getFirst());
            typing.selectAll();
        }
    }

    private void write(Field field) {
        finish();
        active = field;
        typing = new NoteField(font, INSIDE, value(field));
        hint();
    }

    public void finish() {
        if (active != null && active.input() == Field.Input.NAME) {
            rename(typing.value());
        }
        active = null;
        typing = null;
        hints = List.of();
        draft.endStep();
    }

    private void rename(String typed) {
        String old = path.getLast();
        String name = typed.equals(old) ? old : typed.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_./-]+", "_");
        if (name.isEmpty() || name.equals(old)) {
            return;
        }
        if (draft.questsWithoutPage().contains(name)) {
            draft.showQuest(place, name);
        } else {
            draft.renameQuest(old, draft.names(Draft.QUESTS).contains(name) ? draft.freeName(Draft.QUESTS, name) : name);
        }
        path = draft.settings(place);
    }

    private int lineStart() {
        return active.input().isList() ? typing.value().lastIndexOf('\n', typing.cursor() - 1) + 1 : 0;
    }

    private int lineEnd() {
        int end = active.input().isList() ? typing.value().indexOf('\n', typing.cursor()) : -1;
        return end < 0 ? typing.value().length() : end;
    }

    private Stream<String> suggestions() {
        return switch (active.input()) {
            case ITEM -> Suggestions.items();
            case ITEM_OR_TAG -> Suggestions.itemsAndTags();
            case ENTITY -> Suggestions.mobs();
            case PICTURE, NOTE_PICTURE -> Pictures.all().stream();
            case QUEST -> draft.names(Draft.QUESTS).stream();
            case QUESTS -> Stream.concat(draft.names(Draft.QUESTS).stream().filter(name -> !name.equals(path.getLast())),
                    ClientLibrary.library().questIds().stream().filter(id -> !id.startsWith(Library.questId(chapter, ""))));
            case NAME -> draft.questsWithoutPage().stream();
            case STAT_KIND -> Suggestions.kindsOfStatistic();
            case STAT -> Suggestions.statistics(fields.stream().filter(field -> field.input() == Field.Input.STAT_KIND).map(this::value).findFirst().orElseThrow());
            case ADVANCEMENT -> Suggestions.advancements();
            case DIMENSION -> Suggestions.dimensions();
            case BIOMES -> Suggestions.biomes();
            case STRUCTURES -> Suggestions.structures();
            case LOOT_TABLE -> Suggestions.lootTables();
            default -> Stream.empty();
        };
    }

    private void hint() {
        String typed = typing.value().substring(lineStart(), lineEnd());
        boolean untouched = active.input() == Field.Input.NAME && typed.equals(path.getLast());
        hints = suggestions().filter(id -> untouched || id.contains(typed) && !id.equals(typed))
                .sorted(Comparator.comparing((String id) -> !id.substring(id.indexOf(':') + 1).startsWith(typed)).thenComparing(Comparator.naturalOrder()))
                .limit(MOST_HINTS).toList();
    }

    private void choose(String hint) {
        Field field = active;
        if (field.input() == Field.Input.PICTURE && field.name().equals("texture")) {
            JsonObject widget = draft.widget(place);
            Pictures.put(widget, hint);
            draft.replace(place, null, widget);
        } else {
            typing.setValue(typing.value().substring(0, lineStart()) + hint + typing.value().substring(lineEnd()));
            store(field, typing.value());
        }
        finish();
    }

    private void store(Field field, String text) {
        if (field.input() == Field.Input.NAME) {
            return;
        }
        JsonElement before = json(field);
        List<String> lines = text.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
        JsonArray names = new JsonArray();
        lines.forEach(names::add);
        draft.set(path, field.path(), switch (field.input()) {
            case NUMBER -> text.isEmpty() ? null : text.matches("-?\\d{1,6}") ? new JsonPrimitive(Integer.parseInt(text)) : new JsonPrimitive(text);
            case NOTE_PICTURE -> {
                if (text.isEmpty()) {
                    yield null;
                }
                Pictures.Size size = Pictures.all().contains(text) ? Pictures.size(text, Note.WIDEST - 2 * Note.SIDE, PINNED_HEIGHT) : new Pictures.Size(PINNED_HEIGHT, PINNED_HEIGHT);
                JsonObject picture = new JsonObject();
                picture.addProperty("texture", text);
                picture.addProperty("width", size.width());
                picture.addProperty("height", size.height());
                yield picture;
            }
            case QUESTS -> names.isEmpty() ? null : names;
            case BIOMES, STRUCTURES -> names.isEmpty() ? null : names.size() == 1 ? names.get(0) : names;
            case LINE, WORDS -> {
                if (before instanceof JsonObject) {
                    JsonObject translated = new JsonObject();
                    translated.addProperty("translate", text);
                    yield translated;
                }
                yield text.isEmpty() && !field.needed() ? null : new JsonPrimitive(field.input() == Field.Input.LINE ? text.replace('\n', ' ') : text);
            }
            default -> text.isEmpty() && !field.needed() ? null : new JsonPrimitive(text);
        });
    }

    public void key(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE -> finish();
            case InputConstants.KEY_TAB -> {
                List<Field> written = fields.stream().filter(field -> field.input().isWritten()).toList();
                write(written.get(Math.floorMod(written.indexOf(active) + (event.hasShiftDown() ? -1 : 1), written.size())));
                typing.selectAll();
            }
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                if (active.input() == Field.Input.WORDS || active.input().isList()) {
                    type("\n");
                } else {
                    finish();
                }
            }
            default -> {
                String before = typing.value();
                typing.keyPressed(event);
                typed(before);
                if (active.input().isList()) {
                    hint();
                }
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
