package com.mervyn.marginalia.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.Patch;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.editor.Draft;
import com.mervyn.marginalia.editor.Entry;
import com.mervyn.marginalia.editor.Field;
import com.mervyn.marginalia.editor.Piece;
import com.mervyn.marginalia.editor.Settings;
import com.mervyn.marginalia.quest.ChoiceReward;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static final Identifier DYE = Constants.id("edit/dye");
    private static final int DYE_SIZE = 12;
    public static final int DYE_SPACING = DYE_SIZE + 2;
    public static final int DYES_IN_A_ROW = INSIDE / DYE_SPACING;
    private static final int DYE_ROWS = Math.ceilDiv(DyeColor.values().length, DYES_IN_A_ROW);
    private static final Identifier COVER = Constants.id("edit/cover");
    private static final Identifier COVER_TO_DYE = Constants.id("edit/cover_to_dye");
    private static final Identifier COVER_STRAP = Constants.id("edit/cover_strap");
    private static final Identifier COVER_PATCH = Constants.id("edit/cover_patch");
    private static final Identifier HANDLE = Constants.id("edit/handle");
    private static final int HANDLE_REACH = 4;
    public static final int COVER_SCALE = 2;
    private static final int COVER_SPINE = 2 * COVER_SCALE;
    public static final int COVER_LEFT = (WIDTH - Patch.COVER_WIDTH * COVER_SCALE) / 2;
    public static final int COVER_HEIGHT = Patch.COVER_HEIGHT * COVER_SCALE;
    private static final float ITEM_ON_PATCH = 0.85F;
    private static final int PINNED_HEIGHT = 60;
    public static final int ICON = 16;
    public static final int ENTRY_HEIGHT = 18;
    public static final int KINDS_IN_A_ROW = INSIDE / ENTRY_HEIGHT - 1;
    private static final int TITLE_GAP = 2;
    public static final int TITLE_BUTTON_Y = MARGIN - 6;

    private enum TitleButton {
        BACK(EDGE - TITLE_GAP), RAISE(WIDTH - EDGE - 2 * ICON), TAKE_OFF(WIDTH - EDGE - ICON + TITLE_GAP);

        final int x;
        final Identifier icon = Constants.id("edit/" + name().toLowerCase(Locale.ROOT));
        final Component label = Component.translatable("marginalia.edit." + name().toLowerCase(Locale.ROOT));

        TitleButton(int x) {
            this.x = x;
        }
    }

    private record Row(Field field, int y, int height) {
    }

    private record Grip(boolean resizing, int x, int y) {
    }

    private final Font font;
    private final EditScreen screen;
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
    private Grip grip;

    private EditForm(Font font, EditScreen screen, Draft draft, String chapter, Draft.Place place, EditForm parent, Component title, List<Field> fields, List<String> path) {
        this.font = font;
        this.screen = screen;
        this.draft = draft;
        this.chapter = chapter;
        this.place = place;
        this.parent = parent;
        this.title = title;
        this.fields = fields;
        this.path = path;
    }

    public static EditForm of(Font font, EditScreen screen, Draft draft, String chapter, Draft.Place place) {
        Piece piece = Piece.of(draft.widget(place));
        return new EditForm(font, screen, draft, chapter, place, null, Component.translatable("marginalia.edit.piece." + piece.type()), piece.fields(), draft.settings(place));
    }

    public static EditForm book(Font font, EditScreen screen, Draft draft) {
        return new EditForm(font, screen, draft, null, null, null, Component.translatable("marginalia.edit.book"), Settings.BOOK, List.of());
    }

    public EditForm chapter(String id) {
        finish();
        Draft pages = screen.draft(FileKind.CHAPTER, id);
        return pages == null
                ? new EditForm(font, screen, draft, id, null, this, Component.literal(id), List.of(), List.of())
                : new EditForm(font, screen, pages, id, null, this, Component.translatable("marginalia.edit.chapter"), Settings.CHAPTER, List.of());
    }

    public String chapter() {
        return chapter;
    }

    private EditForm open(Field list, String name) {
        finish();
        Entry entry = entry(list, name);
        return new EditForm(font, screen, draft, chapter, place, this, label(entry), entry.fields(), Draft.join(path, list.name(), name));
    }

    public EditForm parent() {
        return parent;
    }

    private List<String> list() {
        return path.isEmpty() ? Settings.CHAPTERS : path.subList(0, path.size() - 1);
    }

    private String name() {
        return path.isEmpty() ? chapter : path.getLast();
    }

    private boolean hasToStay() {
        return parent.draft.names(list()).size() == 1
                && parent.fields.stream().anyMatch(field -> field.needed() && Draft.join(parent.path, field.path().toArray(String[]::new)).equals(list()));
    }

    public EditForm removeEntry() {
        finish();
        if (hasToStay()) {
            return this;
        }
        parent.draft.remove(list(), name());
        return parent;
    }

    public boolean isTyping() {
        return active != null;
    }

    private static JsonArray at(int x, int y) {
        JsonArray at = new JsonArray();
        at.add(x);
        at.add(y);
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
                quest = BookCodecs.quest(draft.get(draft.settings(place)).getAsJsonObject());
            } catch (RuntimeException e) {
                Constants.LOG.debug("Still showing the quest as it was: {}", e.getMessage());
            }
        }
        return quest;
    }

    private Map<String, ?> shown(Field list) {
        Quest quest = quest();
        if (quest == null) {
            return Map.of();
        }
        return switch (list.name()) {
            case Entry.OBJECTIVES -> quest.objectives();
            case Entry.OPTIONS -> quest.rewards().get(name()) instanceof ChoiceReward choice ? choice.options() : Map.of();
            default -> quest.rewards();
        };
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
        return Component.translatable("marginalia.edit.field." + field.label());
    }

    private static int kindRows(Field list) {
        return Math.ceilDiv(Entry.in(list.name()).size(), KINDS_IN_A_ROW);
    }

    private List<Field> shownFields() {
        JsonObject json = (JsonObject) draft.get(path);
        return fields.stream().filter(field -> field.equals(active) || field.applies(json)).toList();
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        int y = MARGIN + LINE_HEIGHT + ROW_GAP;
        for (Field field : shownFields()) {
            if (field.input() == Field.Input.PATCH_PLACE && SewnPatch.item(screen.shownBook()).isEmpty()) {
                continue;
            }
            int height = switch (field.input()) {
                case TICK, STACKED, NUMBER -> LINE_HEIGHT + 1;
                case ENTRIES -> LINE_HEIGHT + (entries(field).size() + kindRows(field)) * ENTRY_HEIGHT;
                case CHAPTERS -> LINE_HEIGHT + entries(field).size() * ENTRY_HEIGHT;
                case COLOUR -> 16;
                case DYE -> LINE_HEIGHT + DYE_ROWS * DYE_SPACING;
                case PATCH_PLACE -> LINE_HEIGHT + COVER_HEIGHT;
                default -> (1 + (field.equals(active) ? typing.getLineCount() : Math.max(1, font.split(Component.literal(value(field)), INSIDE).size()))) * LINE_HEIGHT;
            };
            rows.add(new Row(field, y, height));
            y += height + ROW_GAP;
        }
        return rows;
    }

    public int height() {
        return rows().stream().mapToInt(row -> row.y + row.height).max().orElse(MARGIN + LINE_HEIGHT) + MARGIN;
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
        return switch (button) {
            case BACK -> true;
            case RAISE -> !parent.draft.names(list()).iterator().next().equals(name());
            case TAKE_OFF -> !hasToStay();
        };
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
                parent.draft.raise(list(), name());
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
            canvas.sprite(icon(kinds.get(i)), kindX(kinds.size(), i), y + i / KINDS_IN_A_ROW * ENTRY_HEIGHT - (kinds.get(i) == hovered ? 1 : 0), ICON, ICON);
        }
        if (contains(row, mouseX, mouseY) && mouseY < row.y + LINE_HEIGHT) {
            drawHelp(canvas, row.field);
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
        Object shown = shown(field).get(name);
        if (shown instanceof TrackedObjective objective) {
            picture = objective.pictures().stream().findFirst().orElse(ItemStack.EMPTY);
            text = objective.label().map(TextBlock::styled).orElse(objective.name().getString().isEmpty() ? picture.getHoverName() : objective.name());
        } else if (shown instanceof GivenReward reward) {
            picture = reward.picture();
            text = reward.describe().orElse(picture.getHoverName());
        }
        if (picture.isEmpty()) {
            canvas.sprite(icon(entry), MARGIN, y, ICON, ICON);
        } else {
            canvas.item(picture, MARGIN, y);
            canvas.count(picture, MARGIN, y);
        }
        drawName(canvas, text, y, hovered);
    }

    private void drawName(PageCanvas canvas, Component text, int y, boolean hovered) {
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

    private void drawChapters(PageCanvas canvas, Row row, int mouseX, int mouseY) {
        canvas.text(label(row.field).getVisualOrderText(), MARGIN, row.y, Ink.ink().faded());
        int y = row.y + LINE_HEIGHT;
        String hovered = contains(row, mouseX, mouseY) ? entryAt(row, mouseY) : null;
        for (String id : entries(row.field)) {
            canvas.item(screen.tabs().icon(id), MARGIN, y);
            drawName(canvas, screen.tabs().title(id), y, id.equals(hovered));
            y += ENTRY_HEIGHT;
        }
    }

    private void drawDyes(PageCanvas canvas, Row row, int mouseX, int mouseY) {
        canvas.text(label(row.field).getVisualOrderText(), MARGIN, row.y, Ink.ink().faded());
        DyeColor hovered = contains(row, mouseX, mouseY) ? dyeAt(row, mouseX, mouseY) : null;
        for (DyeColor dye : DyeColor.values()) {
            int x = MARGIN + dye.ordinal() % DYES_IN_A_ROW * DYE_SPACING;
            int y = row.y + LINE_HEIGHT + dye.ordinal() / DYES_IN_A_ROW * DYE_SPACING;
            boolean chosen = dye.getName().equals(value(row.field));
            canvas.tinted(DYE, x, y - (chosen ? 2 : 0), DYE_SIZE, DYE_SIZE, Ink.ink().dyed(dye.getName()));
            if (chosen) {
                canvas.sprite(LINE, x, y + DYE_SIZE, DYE_SIZE, 1);
            }
        }
        if (hovered != null) {
            canvas.tooltip(Component.translatable("color.minecraft." + hovered.getName()));
            canvas.handCursor();
        }
    }

    private void drawPatchPlace(PageCanvas canvas, Row row, int mouseX, int mouseY) {
        canvas.text(label(row.field).getVisualOrderText(), MARGIN, row.y, Ink.ink().faded());
        Book book = screen.shownBook();
        int top = row.y + LINE_HEIGHT;
        int left = COVER_LEFT - COVER_SPINE;
        int width = COVER_SPINE + Patch.COVER_WIDTH * COVER_SCALE;
        canvas.sprite(COVER, left, top, width, COVER_HEIGHT);
        if (!book.coverColour().isEmpty()) {
            canvas.tinted(COVER_TO_DYE, left, top, width, COVER_HEIGHT, Ink.ink().dyed(book.coverColour()));
        }
        int x = COVER_LEFT + book.patch().at().x() * COVER_SCALE;
        int y = top + book.patch().at().y() * COVER_SCALE;
        int size = book.patch().size() * COVER_SCALE;
        canvas.sprite(COVER_PATCH, x, y, size, size);
        float itemSize = size * ITEM_ON_PATCH;
        canvas.push();
        canvas.move(x + (size - itemSize) / 2, y + (size - itemSize) / 2);
        canvas.stretch(itemSize / 16, itemSize / 16);
        canvas.item(SewnPatch.item(book), 0, 0);
        canvas.pop();
        canvas.sprite(COVER_STRAP, left, top, width, COVER_HEIGHT);
        canvas.sprite(HANDLE, x + size - 2, y + size - 2, 5, 5);
        Grip over = grip == null ? gripAt(row, mouseX, mouseY) : grip;
        if (over != null && over.resizing) {
            canvas.dragCursor();
        } else if (over != null) {
            canvas.grabCursor();
        }
        boolean onCover = mouseX >= left && mouseX < left + width && mouseY >= top;
        if (grip == null && !onCover && contains(row, mouseX, mouseY)) {
            canvas.tooltip(Component.translatable("marginalia.edit.help." + row.field.label()));
        }
    }

    private Grip gripAt(Row row, int mouseX, int mouseY) {
        Patch patch = screen.shownBook().patch();
        int x = mouseX - COVER_LEFT - patch.at().x() * COVER_SCALE;
        int y = mouseY - row.y - LINE_HEIGHT - patch.at().y() * COVER_SCALE;
        int size = patch.size() * COVER_SCALE;
        if (Math.abs(x - size) <= HANDLE_REACH && Math.abs(y - size) <= HANDLE_REACH) {
            return new Grip(true, x - size, y - size);
        }
        return x >= 0 && y >= 0 && x < size && y < size ? new Grip(false, x, y) : null;
    }

    private void dragPatch(Row row, int mouseX, int mouseY) {
        Patch patch = screen.shownBook().patch();
        int x = Math.round((float) (mouseX - grip.x - COVER_LEFT) / COVER_SCALE);
        int y = Math.round((float) (mouseY - grip.y - row.y - LINE_HEIGHT) / COVER_SCALE);
        if (grip.resizing) {
            int size = patch.resizedTo(Math.max(x - patch.at().x(), y - patch.at().y()));
            draft.set(path, Settings.PATCH_SIZE, size == Patch.NONE.size() ? null : new JsonPrimitive(size));
        } else {
            Spot spot = patch.movedTo(x, y);
            draft.set(path, row.field.path(), spot.equals(Patch.NONE.at()) ? null : at(spot.x(), spot.y()));
        }
    }

    private static DyeColor dyeAt(Row row, int x, int y) {
        int column = (x - MARGIN) / DYE_SPACING;
        int line = Math.floorDiv(y - row.y - LINE_HEIGHT, DYE_SPACING);
        return line < 0 || column >= DYES_IN_A_ROW ? null
                : Arrays.stream(DyeColor.values()).skip((long) line * DYES_IN_A_ROW + column).findFirst().orElse(null);
    }

    private String entryAt(Row row, int y) {
        int index = Math.floorDiv(y - row.y - LINE_HEIGHT, ENTRY_HEIGHT);
        return index < 0 ? null : entries(row.field).stream().skip(index).findFirst().orElse(null);
    }

    private static int kindX(int count, int index) {
        return WIDTH - MARGIN - (Math.min(count, KINDS_IN_A_ROW) - index % KINDS_IN_A_ROW) * ENTRY_HEIGHT;
    }

    private Entry kindAt(Row row, int x, int y) {
        List<Entry> kinds = Entry.in(row.field.name());
        int column = Math.floorDiv(x - kindX(kinds.size(), 0), ENTRY_HEIGHT);
        int line = Math.floorDiv(y - row.y - row.height, ENTRY_HEIGHT) + kindRows(row.field);
        return column < 0 || column >= KINDS_IN_A_ROW || line < 0 ? null : kinds.stream().skip((long) line * KINDS_IN_A_ROW + column).findFirst().orElse(null);
    }

    private EditForm clickEntries(Row row, int x, int y) {
        finish();
        Entry kind = kindAt(row, x, y);
        if (kind != null) {
            String name = draft.freeName(Draft.join(path, row.field.name()), kind.id());
            draft.add(path, row.field.name(), name, kind.fresh(Component.translatable("marginalia.edit.new.entry").getString()));
            EditForm form = open(row.field, name);
            form.writeFirst();
            return form;
        }
        String name = entryAt(row, y);
        return name == null ? this : open(row.field, name);
    }

    private void drawRow(PageCanvas canvas, Row row, int mouseX, int mouseY) {
        boolean hovered = contains(row, mouseX, mouseY);
        switch (row.field.input()) {
            case ENTRIES -> drawEntries(canvas, row, mouseX, mouseY);
            case CHAPTERS -> drawChapters(canvas, row, mouseX, mouseY);
            case DYE -> drawDyes(canvas, row, mouseX, mouseY);
            case PATCH_PLACE -> drawPatchPlace(canvas, row, mouseX, mouseY);
            case TICK, STACKED -> {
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
        if (hovered && row.field.input() != Field.Input.ENTRIES && row.field.input() != Field.Input.CHAPTERS && row.field.input() != Field.Input.PATCH_PLACE) {
            boolean onLabel = !row.field.input().isWritten() && row.field.input() != Field.Input.DYE || mouseY < row.y + LINE_HEIGHT;
            if (onLabel && !row.field.equals(active)) {
                drawHelp(canvas, row.field);
            }
            if (row.field.input().isWritten()) {
                canvas.textCursor();
            } else {
                canvas.handCursor();
            }
        }
    }

    private static void drawHelp(PageCanvas canvas, Field field) {
        String help = "marginalia.edit.help." + field.label();
        if (Language.getInstance().has(help)) {
            canvas.tooltip(Component.translatable(help));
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
        return field.input() == Field.Input.STACKED ? json(field) == null : field.isTicked(json(field));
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
            case CHAPTERS -> {
                String id = entryAt(clicked, y);
                return id == null ? this : chapter(id);
            }
            case DYE -> {
                DyeColor dye = dyeAt(clicked, x, y);
                if (dye != null) {
                    draft.set(path, field.path(), dye.getName().equals(value(field)) ? null : new JsonPrimitive(dye.getName()));
                }
            }
            case PATCH_PLACE -> grip = gripAt(clicked, x, y);
            case TICK -> draft.set(path, field.path(), isTicked(field) ? field.off() : field.on());
            case STACKED -> draft.set(path, field.path(), isTicked(field) ? at(Page.MARGIN, Page.MARGIN) : null);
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
        if (grip != null) {
            rows().stream().filter(row -> row.field.input() == Field.Input.PATCH_PLACE).forEach(row -> dragPatch(row, x, mouseY + scroll));
        }
        if (dragging) {
            rows().stream().filter(row -> row.field.equals(active)).forEach(row -> seek(row, x, mouseY + scroll, true));
            hint();
        }
    }

    public void release() {
        dragging = false;
        if (grip != null) {
            grip = null;
            draft.endStep();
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
        } else if (active != null && active.input() == Field.Input.CHAPTER && otherChapters().anyMatch(typing.value()::equals)) {
            draft.append(Settings.CHAPTERS, typing.value());
        }
        active = null;
        typing = null;
        dragging = false;
        grip = null;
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

    private Stream<String> otherChapters() {
        return ClientLibrary.library().chapters().keySet().stream().filter(id -> !draft.names(Settings.CHAPTERS).contains(id));
    }

    private Stream<String> suggestions() {
        return switch (active.input()) {
            case ITEM -> Suggestions.items();
            case ITEM_OR_TAG -> Suggestions.itemsAndTags();
            case BLOCK_OR_TAG -> Suggestions.blocksAndTags();
            case ENTITY -> Suggestions.mobs();
            case ENTITY_OR_TAG -> Suggestions.entitiesAndTags();
            case FLUID_OR_TAG -> Suggestions.fluidsAndTags();
            case PICTURE, NOTE_PICTURE -> Pictures.all().stream();
            case QUEST -> draft.names(Draft.QUESTS).stream();
            case QUESTS -> Stream.concat(draft.names(Draft.QUESTS).stream().filter(name -> !name.equals(path.getLast())),
                    ClientLibrary.library().questIds().stream().filter(id -> !id.startsWith(Library.questId(chapter, ""))));
            case NAME -> draft.questsWithoutPage().stream();
            case CHAPTER -> otherChapters();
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
        if (field.input() == Field.Input.NAME || field.input() == Field.Input.CHAPTER) {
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
        }, field.insteadOf());
    }

    public void key(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE -> finish();
            case InputConstants.KEY_TAB -> {
                List<Field> written = shownFields().stream().filter(field -> field.input().isWritten()).toList();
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
