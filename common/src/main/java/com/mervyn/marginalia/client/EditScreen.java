package com.mervyn.marginalia.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Widget;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.editor.BookSaver;
import com.mervyn.marginalia.editor.Draft;
import com.mervyn.marginalia.editor.Entry;
import com.mervyn.marginalia.editor.Piece;
import com.mervyn.marginalia.editor.Settings;
import com.mervyn.marginalia.network.SavePayload;
import com.mervyn.marginalia.network.SavedPayload;
import com.mervyn.marginalia.platform.Services;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public class EditScreen extends CanvasScreen {

    private enum Tool {
        UNDO, REDO, ADD_PAGE, REMOVE_PAGE, SAVE, CLOSE;

        final Identifier icon = Constants.id("edit/" + name().toLowerCase(Locale.ROOT));
        final Component label = Component.translatable("marginalia.edit." + name().toLowerCase(Locale.ROOT));
    }

    private record Shown(Draft.Place place, Piece piece, int x, int y, int width, int height, Page.Piece block, Paper paper) {

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }

        boolean isOverHandle(int mouseX, int mouseY) {
            return piece.canResize() && Math.abs(mouseX - x - width) <= HANDLE && Math.abs(mouseY - y - height) <= HANDLE;
        }
    }

    private record Held(Piece piece, Shown shown, int gripX, int gripY, int fromX, int fromY, boolean resizing, int width, int height) {
    }

    private record Source(FileKind kind, String id) {

        String text() {
            return ClientLibrary.source(kind, id);
        }
    }

    private static final Identifier NEW_CHAPTER = Constants.id("edit/new_chapter");
    private static final Identifier NEW_CHAPTER_HOVERED = Constants.id("edit/new_chapter_hovered");
    private static final Identifier PAPER = Constants.id("book/scrap");
    private static final Identifier FRAME = Constants.id("edit/frame");
    private static final Identifier FRAME_HOVERED = Constants.id("edit/frame_hovered");
    private static final Identifier HANDLE_SPRITE = Constants.id("edit/handle");
    private static final Identifier INSERT = Constants.id("edit/insert");
    private static final int HANDLE = 4;
    private static final int ICON = 16;
    private static final int BUTTON = 22;
    private static final int GAP = 4;
    private static final int SMALLEST_PICTURE = 8;
    private static final int NEW_PICTURE = 64;
    private static final int DROPPED_HEIGHT = Page.HEIGHT / 2;
    private static final int FAN = 8;
    private static final int MESSAGE_MILLIS = 5000;
    static final float OUT_OF_USE = 0.35F;

    private static final Map<Source, Draft> DRAFTS = new HashMap<>();
    private static final Deque<Draft> DONE = new ArrayDeque<>();
    private static final Deque<Draft> UNDONE = new ArrayDeque<>();
    private static ClientPacketListener server;
    private static Source saving;

    private final BookScreen book;
    private final Moments moments = new Moments();
    private String chapter;
    private int spread;
    private ChapterTabs tabs;
    private Book shownBook;
    private int left;
    private int top;
    private int revision = -1;
    private JsonObject drawn;
    private JsonObject drawnBook;
    private int drawnSpread;
    private List<Page> pages = List.of();
    private List<Shown> shown = List.of();
    private Set<String> knownProblems = Set.of();
    private Component problem;
    private Component warning;
    private Component message;
    private long messageSince;
    private Draft.Place selected;
    private EditForm form;
    private Held held;
    private boolean moved;
    private JsonObject copied;
    private JsonObject copiedQuest;
    private String cutFrom;

    private EditScreen(BookScreen book, PageRef page) {
        super(Component.translatable("marginalia.edit"));
        this.book = book;
        chapter = page.chapter();
        if (!chapters().contains(chapter)) {
            chapter = chapters().stream().findFirst().orElseGet(this::addChapter);
        }
        for (int i = 0; i < draft().spreads(); i++) {
            if (draft().spreadId(i).equals(page.spread())) {
                spread = i;
            }
        }
    }

    public static void open() {
        if (server != Minecraft.getInstance().getConnection()) {
            server = Minecraft.getInstance().getConnection();
            DRAFTS.clear();
            DONE.clear();
            UNDONE.clear();
            saving = null;
        }
        if (current() instanceof BookScreen book) {
            book.edit(new EditScreen(book, book.shownPage()));
        }
    }

    public static void receive(SavedPayload payload) {
        Draft draft = saving == null ? null : DRAFTS.get(saving);
        if (draft != null && saving.text() != null) {
            draft.rebase(saving.text());
        }
        saving = null;
        if (current() instanceof EditScreen screen) {
            screen.say(payload.message());
        } else {
            Minecraft.getInstance().player.sendOverlayMessage(payload.message());
        }
        if (payload.worked()) {
            save();
        }
    }

    private static Draft keep(Source source, Draft draft) {
        draft.onStep(() -> {
            DONE.push(draft);
            UNDONE.clear();
        });
        DRAFTS.put(source, draft);
        return draft;
    }

    Draft draft(FileKind kind, String id) {
        Source source = new Source(kind, id);
        Draft draft = DRAFTS.get(source);
        return draft != null || source.text() == null ? draft : keep(source, new Draft(source.text()));
    }

    private Draft draft() {
        return draft(FileKind.CHAPTER, chapter);
    }

    private Draft bookDraft() {
        return draft(FileKind.BOOK, book.bookId());
    }

    private List<String> chapters() {
        return bookDraft().names(Settings.CHAPTERS).stream().filter(id -> draft(FileKind.CHAPTER, id) != null).toList();
    }

    ChapterTabs tabs() {
        return tabs;
    }

    private String addChapter() {
        String id = book.bookId() + "/" + bookDraft().freeName(Settings.CHAPTERS, "chapter");
        keep(new Source(FileKind.CHAPTER, id), new Draft(BookSaver.freshChapter()));
        bookDraft().append(Settings.CHAPTERS, id);
        return id;
    }

    private void turnToChapter(String id) {
        chapter = id;
        spread = 0;
        drawn = null;
        BookSounds.pageTurn();
    }

    private void show(EditForm settings) {
        select(null);
        form = settings;
    }

    Book shownBook() {
        return shownBook;
    }

    private EditForm bookForm() {
        return EditForm.book(font, this, bookDraft());
    }

    @Override
    protected void init() {
        left = width / 2 - Page.WIDTH;
        top = (height - Page.HEIGHT) / 2;
    }

    private void refresh() {
        revision = ClientLibrary.revision();
        Set<Draft> before = Set.copyOf(DRAFTS.values());
        DRAFTS.entrySet().removeIf(entry -> {
            String source = entry.getKey().text();
            return source == null ? !entry.getValue().isNew() : entry.getValue().isSaved() && source.hashCode() != entry.getValue().basedOn();
        });
        DONE.removeIf(draft -> !DRAFTS.containsValue(draft));
        UNDONE.removeIf(draft -> !DRAFTS.containsValue(draft));
        Library library = ClientLibrary.library();
        if (!library.books().containsKey(book.bookId()) || !findChapter()) {
            onClose();
            return;
        }
        if (!before.contains(draft()) || !before.contains(bookDraft())) {
            held = null;
            select(null);
        }
        shownBook = library.books().get(book.bookId());
        tabs = new ChapterTabs(library, shownBook);
        knownProblems = Set.copyOf(library.problems());
        drawn = null;
    }

    private boolean findChapter() {
        List<String> chapters = chapters();
        if (!chapters.isEmpty() && !chapters.contains(chapter)) {
            turnToChapter(chapters.getFirst());
        }
        return !chapters.isEmpty();
    }

    private void layOut() {
        spread = Math.clamp(spread, 0, draft().spreads() - 1);
        if (selected != null && (selected.spread() != spread || !draft().has(selected))) {
            select(null);
        }
        if (draft().json() == drawn && bookDraft().json() == drawnBook && spread == drawnSpread) {
            return;
        }
        if (!draft().isSaved() || !bookDraft().isSaved()) {
            message = null;
        }
        drawn = draft().json();
        drawnBook = bookDraft().json();
        drawnSpread = spread;
        try {
            Chapter parsed = BookCodecs.chapter(drawn);
            shownBook = BookCodecs.book(drawnBook);
            Map<String, Book> books = new HashMap<>(ClientLibrary.library().books());
            books.put(book.bookId(), shownBook);
            Map<String, Chapter> chapters = new HashMap<>(ClientLibrary.library().chapters());
            chapters.putAll(unsavedChapters());
            chapters.put(chapter, parsed);
            tabs = new ChapterTabs(new Library(books, chapters), shownBook);
            List<String> problems = new Library(books, Map.copyOf(chapters)).problems();
            chapters.put(chapter, parsed.unlocked());
            Library library = new Library(books, chapters);
            Spread shownSpread = parsed.spreads().get(spread);
            PageRef ref = new PageRef(chapter, shownSpread.id());
            pages = new PageWriter(font, library, moments, target -> {
            }).spread(ref);
            shown = new ArrayList<>();
            lay(ref, shownSpread.left(), false);
            lay(ref, shownSpread.right(), true);
            problem = null;
            warning = warning(shownSpread, problems);
        } catch (Exception e) {
            problem = Component.literal(String.valueOf(e.getMessage()).split(";? missed input|\n")[0]);
        }
    }

    private Map<String, Chapter> unsavedChapters() {
        Map<String, Chapter> chapters = new HashMap<>();
        DRAFTS.forEach((source, draft) -> {
            if (source.kind == FileKind.CHAPTER && !draft.isSaved()) {
                try {
                    chapters.put(source.id, BookCodecs.chapter(draft.json()));
                } catch (RuntimeException e) {
                    Constants.LOG.debug("Still showing {} as it was: {}", source.id, e.getMessage());
                }
            }
        });
        return chapters;
    }

    private Component warning(Spread spread, List<String> problems) {
        ResourceManager files = minecraft.getResourceManager();
        return Stream.concat(spread.left().stream(), spread.right().stream()).flatMap(EditScreen::pictures)
                .filter(picture -> files.getResource(Identifier.parse(picture)).isEmpty()).findFirst()
                .map(picture -> Component.translatable("marginalia.edit.no_picture", picture))
                .or(() -> pages.stream().filter(Page::isOverfull).findFirst().map(page -> Component.translatable("marginalia.edit.too_full")))
                .or(() -> problems.stream().filter(problem -> !knownProblems.contains(problem)).findFirst().map(Component::literal))
                .orElse(null);
    }

    private static Stream<String> pictures(Widget widget) {
        return switch (widget) {
            case Widget.Image image -> Stream.concat(Stream.of(image.texture()), image.coloured().stream());
            case Widget.Note note -> note.picture().map(Widget.Picture::texture).stream();
            default -> Stream.empty();
        };
    }

    private void lay(PageRef ref, List<Widget> widgets, boolean right) {
        int side = right ? Page.WIDTH : 0;
        for (Page.Piece block : pages.get(right ? 1 : 0).pieces()) {
            Draft.Place place = new Draft.Place(spread, right, block.widget());
            shown.add(new Shown(place, Piece.of(draft().widget(place)), side + block.left(), block.y(), block.block().width(), block.block().height(), block, null));
        }
        for (int i = 0; i < widgets.size(); i++) {
            if (widgets.get(i) instanceof Widget.Note note) {
                Paper paper = new Paper(font, note, Library.noteKey(ref, note.id()), ref, right, null, target -> {
                });
                shown.add(new Shown(new Draft.Place(spread, right, i), Piece.NOTE, side + paper.spot().x(), paper.spot().y(), paper.width(), paper.height(), null, paper));
            }
        }
    }

    private Shown at(int x, int y) {
        return shown.reversed().stream().filter(piece -> draft().has(piece.place) && piece.contains(x, y)).findFirst().orElse(null);
    }

    private Shown selectedPiece() {
        return selected == null ? null : shown.stream().filter(piece -> piece.place.equals(selected)).findFirst().orElse(null);
    }

    private void select(Draft.Place place) {
        if (place != null && place.equals(selected)) {
            return;
        }
        if (form != null) {
            form.finish();
        }
        selected = place;
        form = place == null ? null : EditForm.of(font, this, draft(), chapter, place);
    }

    private int coverLeft() {
        return (width - BookScreen.COVER_WIDTH) / 2;
    }

    private int labelRoom() {
        int widest = IntStream.range(0, Piece.values().length).map(i -> font.width(label(Piece.values()[i]))).max().orElse(0);
        return coverLeft() >= BUTTON + widest + 3 * GAP ? widest + GAP : 0;
    }

    private static Component label(Piece piece) {
        return Component.translatable("marginalia.edit.piece." + piece.type());
    }

    private int trayX() {
        return Math.max(1, coverLeft() - BUTTON - labelRoom() - 2 * GAP);
    }

    private int trayY(int index) {
        int count = Piece.values().length;
        return (height - count * BUTTON) / 2 + index * BUTTON;
    }

    private Piece trayAt(double x, double y) {
        for (Piece piece : Piece.values()) {
            if (x >= trayX() && x < trayX() + BUTTON + labelRoom() && y >= trayY(piece.ordinal()) && y < trayY(piece.ordinal()) + BUTTON - 1) {
                return piece;
            }
        }
        return null;
    }

    private int toolsX() {
        return (width - Tool.values().length * BUTTON) / 2;
    }

    private int toolsY() {
        return Math.min(height - BUTTON - 1, (height + BookScreen.COVER_HEIGHT) / 2 + GAP);
    }

    private Tool toolAt(double x, double y) {
        int index = Math.floorDiv((int) x - toolsX(), BUTTON);
        return y >= toolsY() && y < toolsY() + BUTTON && index >= 0 && index < Tool.values().length ? Tool.values()[index] : null;
    }

    private int formX() {
        int beside = coverLeft() + BookScreen.COVER_WIDTH + GAP;
        return beside + EditForm.WIDTH <= width ? beside : left + (selected == null || selected.right() ? 0 : Page.WIDTH) + (Page.WIDTH - EditForm.WIDTH) / 2;
    }

    private int formRoom() {
        return height - 2 * GAP;
    }

    private int formY() {
        return Math.max(GAP, (height - form.height()) / 2);
    }

    private boolean isOverForm(double x, double y) {
        int insideX = (int) x - (form == null ? 0 : formX());
        int insideY = (int) y - (form == null ? 0 : formY());
        return form != null && held == null && (form.contains(insideX, insideY, formRoom()) || form.isOverHints(insideX, insideY));
    }

    private boolean canUse(Tool tool) {
        return switch (tool) {
            case UNDO -> next(DONE, Draft::canUndo) != null;
            case REDO -> next(UNDONE, Draft::canRedo) != null;
            case REMOVE_PAGE -> draft().spreads() > 1;
            case SAVE -> saving == null && problem == null && unsaved().findAny().isPresent();
            case ADD_PAGE, CLOSE -> true;
        };
    }

    @Override
    protected void draw(PageCanvas canvas, int mouseX, int mouseY) {
        if (revision != ClientLibrary.revision()) {
            refresh();
            if (current() != this) {
                return;
            }
        }
        if (!findChapter()) {
            onClose();
            return;
        }
        layOut();
        moments.frame(Util.getMillis(), true);
        BookScreen.drawCover(canvas, width, height, shownBook);
        boolean covered = isOverForm(mouseX, mouseY) || held != null;
        int x = covered ? BookScreen.AWAY : mouseX - left;
        int y = covered ? BookScreen.AWAY : mouseY - top;
        int tabsX = form != null && form.isTyping() ? BookScreen.AWAY : x;
        canvas.push();
        canvas.move(left, top);
        drawTabs(canvas, tabsX, y, false);
        for (int side = 0; side < 2 && side < pages.size(); side++) {
            canvas.push();
            canvas.move(side * Page.WIDTH, 0);
            BookScreen.drawPaper(canvas, spread, side == 1);
            pages.get(side).pieces().stream().filter(piece -> !isLifted(piece)).forEach(piece -> piece.draw(canvas, BookScreen.AWAY, BookScreen.AWAY));
            canvas.pop();
        }
        drawTabs(canvas, tabsX, y, true);
        shown.stream().filter(piece -> piece.paper != null && !(isLifting() && held.shown == piece))
                .forEach(piece -> piece.paper.draw(canvas, piece.x, piece.y, BookScreen.AWAY, BookScreen.AWAY, 0));
        if (!isLifting()) {
            drawFrames(canvas, x, y);
        }
        if (held != null) {
            drawHeld(canvas, mouseX - left, mouseY - top);
        }
        canvas.pop();
        drawTray(canvas, covered ? BookScreen.AWAY : mouseX, mouseY);
        drawTools(canvas, covered ? BookScreen.AWAY : mouseX, mouseY);
        if (form != null && held == null) {
            form.draw(canvas, formX(), formY(), formRoom(), mouseX, mouseY);
        }
        drawMessage(canvas);
    }

    private boolean isLifting() {
        return held != null && moved && !held.resizing;
    }

    private boolean isLifted(Page.Piece piece) {
        return isLifting() && held.shown != null && held.shown.block == piece;
    }

    private void drawTabs(PageCanvas canvas, int x, int y, boolean overPages) {
        if (!overPages) {
            BookScreen.drawIndexTab(canvas, x, y, Component.translatable("marginalia.edit.book"));
            boolean hovered = isOverNewChapter(x, y);
            canvas.sprite(hovered ? NEW_CHAPTER_HOVERED : NEW_CHAPTER, BookScreen.CHAPTER_TABS_X, newChapterY(), ChapterTabs.WIDTH, ChapterTabs.HEIGHT);
            if (hovered) {
                canvas.handCursor();
                canvas.tooltip(Component.translatable("marginalia.edit.new_chapter"));
            }
        }
        if (chapter.equals(tabAt(x, y))) {
            canvas.tooltip(Component.translatable("marginalia.edit.chapter"));
        }
        canvas.push();
        canvas.move(BookScreen.CHAPTER_TABS_X, BookScreen.CHAPTER_TABS_Y);
        tabs.draw(canvas, x - BookScreen.CHAPTER_TABS_X, y - BookScreen.CHAPTER_TABS_Y, chapter, overPages);
        canvas.pop();
    }

    private String tabAt(int x, int y) {
        return tabs.at(x - BookScreen.CHAPTER_TABS_X, y - BookScreen.CHAPTER_TABS_Y);
    }

    private int newChapterY() {
        return BookScreen.CHAPTER_TABS_Y + tabs.bottom() + GAP;
    }

    private boolean isOverNewChapter(int x, int y) {
        return x >= BookScreen.CHAPTER_TABS_X && x < BookScreen.CHAPTER_TABS_X + ChapterTabs.WIDTH && y >= newChapterY() && y < newChapterY() + ChapterTabs.HEIGHT;
    }

    private void drawFrames(PageCanvas canvas, int x, int y) {
        Shown chosen = selectedPiece();
        Shown hovered = at(x, y);
        if (hovered != null && hovered != chosen) {
            canvas.sprite(FRAME_HOVERED, hovered.x - 2, hovered.y - 2, hovered.width + 4, hovered.height + 4);
        }
        if (hovered != null) {
            canvas.handCursor();
        }
        if (chosen != null) {
            canvas.sprite(FRAME, chosen.x - 2, chosen.y - 2, chosen.width + 4, chosen.height + 4);
            if (chosen.piece.canResize()) {
                canvas.sprite(HANDLE_SPRITE, chosen.x + chosen.width - 2, chosen.y + chosen.height - 2, 5, 5);
                if (chosen.isOverHandle(x, y)) {
                    canvas.grabCursor();
                }
            }
        }
    }

    private void drawHeld(PageCanvas canvas, int x, int y) {
        canvas.grabCursor();
        if (!isLifting()) {
            return;
        }
        if (!held.piece.isLoose() && isOverBook(x, y)) {
            canvas.sprite(INSERT, (x >= Page.WIDTH ? Page.WIDTH : 0) + Page.MARGIN, insertY(x, y), Page.TEXT_WIDTH, 3);
        }
        int heldX = x - held.gripX;
        int heldY = y - held.gripY;
        if (held.shown == null) {
            canvas.sprite(PAPER, heldX, heldY, BUTTON, BUTTON);
            canvas.sprite(icon(held.piece), heldX + 3, heldY + 3, ICON, ICON);
        } else if (held.shown.paper != null) {
            held.shown.paper.draw(canvas, heldX, heldY, BookScreen.AWAY, BookScreen.AWAY, 2);
        } else {
            canvas.push();
            canvas.move(heldX - held.shown.block.block().left(), heldY);
            held.shown.block.block().draw(canvas, BookScreen.AWAY, BookScreen.AWAY);
            canvas.pop();
        }
        if (held.shown != null && !isOverBook(x, y)) {
            canvas.tooltip(Component.translatable("marginalia.note.throw_away"));
        }
    }

    private static Identifier icon(Piece piece) {
        return Constants.id("edit/" + piece.type());
    }

    private void drawTray(PageCanvas canvas, int mouseX, int mouseY) {
        Piece hovered = trayAt(mouseX, mouseY);
        int room = labelRoom();
        for (Piece piece : Piece.values()) {
            int x = trayX();
            int y = trayY(piece.ordinal());
            canvas.sprite(PAPER, x, y, BUTTON + room, BUTTON);
            canvas.sprite(icon(piece), x + 3, y + 3 - (piece == hovered ? 1 : 0), ICON, ICON);
            if (room > 0) {
                canvas.text(label(piece).getVisualOrderText(), x + BUTTON, y + 7, piece == hovered ? Ink.ink().link() : Ink.ink().text());
            }
        }
        if (hovered != null) {
            canvas.handCursor();
            canvas.tooltip(Component.translatable("marginalia.edit.drag", label(hovered)));
        }
    }

    private void drawTools(PageCanvas canvas, int mouseX, int mouseY) {
        canvas.sprite(PAPER, toolsX() - 3, toolsY() - 1, Tool.values().length * BUTTON + 6, BUTTON + 2);
        Tool hovered = toolAt(mouseX, mouseY);
        for (Tool tool : Tool.values()) {
            canvas.sprite(tool.icon, toolsX() + tool.ordinal() * BUTTON + 3, toolsY() + 3 - (tool == hovered && canUse(tool) ? 1 : 0), ICON, ICON, canUse(tool) ? 1 : OUT_OF_USE);
        }
        if (hovered != null) {
            canvas.tooltip(hovered.label);
            if (canUse(hovered)) {
                canvas.handCursor();
            }
        }
    }

    private void drawMessage(PageCanvas canvas) {
        if (message != null && Util.getMillis() - messageSince > MESSAGE_MILLIS) {
            message = null;
        }
        Component text = problem != null ? problem : message != null ? message : warning;
        if (text == null) {
            return;
        }
        List<FormattedCharSequence> lines = font.split(text, BookScreen.COVER_WIDTH - 40);
        int widest = lines.stream().mapToInt(font::width).max().orElse(0);
        int y = 2;
        canvas.sprite(PAPER, (width - widest) / 2 - 8, y, widest + 16, lines.size() * TextBlock.LINE_HEIGHT + 9);
        for (int i = 0; i < lines.size(); i++) {
            canvas.text(lines.get(i), (width - widest) / 2, y + 5 + i * TextBlock.LINE_HEIGHT, text != message ? Ink.ink().link() : Ink.ink().text());
        }
    }

    private void say(Component text) {
        message = text;
        messageSince = Util.getMillis();
    }

    private static boolean isOverBook(int x, int y) {
        return x >= -Spot.OVERHANG && x < 2 * Page.WIDTH + Spot.OVERHANG && y >= 0 && y < Page.HEIGHT;
    }

    private List<Shown> stack(boolean right) {
        return shown.stream().filter(piece -> piece.block != null && piece.place.right() == right && draft().has(piece.place) && !draft().widget(piece.place).has("at")).toList();
    }

    private Shown below(int x, int y) {
        return stack(x >= Page.WIDTH).stream().filter(piece -> y < piece.y + piece.height / 2).findFirst().orElse(null);
    }

    private int insertY(int x, int y) {
        Shown below = below(x, y);
        List<Shown> stack = stack(x >= Page.WIDTH);
        return below != null ? below.y - 4 : stack.isEmpty() ? Page.MARGIN : stack.getLast().y + stack.getLast().height + 1;
    }

    private Draft.Place dropPlace(int x, int y) {
        boolean right = x >= Page.WIDTH;
        Shown below = below(x, y);
        return new Draft.Place(spread, right, below == null ? draft().count(spread, right) : below.place.index());
    }

    private static JsonArray json(Spot spot) {
        JsonArray at = new JsonArray();
        at.add(spot.x());
        at.add(spot.y());
        return at;
    }

    private static Spot keepOn(Piece piece, boolean right, Spot spot, int width, int height) {
        return piece == Piece.NOTE ? spot.on(right, width, height)
                : new Spot(Math.clamp(spot.x(), 0, Math.max(0, Page.WIDTH - width)), Math.clamp(spot.y(), 0, Math.max(0, Page.HEIGHT - height)));
    }

    private JsonObject fresh(Piece piece) {
        JsonObject widget = new JsonObject();
        widget.addProperty("type", piece.type());
        switch (piece) {
            case HEADING, TEXT -> widget.addProperty("text", Component.translatable("marginalia.edit.new." + piece.type()).getString());
            case IMAGE -> widget.addProperty("texture", Constants.id("textures/gui/sprites/edit/empty_picture.png").toString());
            case ITEM -> widget.addProperty("item", "minecraft:compass");
            case ENTITY -> widget.addProperty("entity", "minecraft:fox");
            case QUEST -> widget.addProperty("quest", draft().freeName(Draft.QUESTS, piece.type()));
            case NOTE -> {
                Set<String> taken = shown.stream().filter(other -> other.piece == Piece.NOTE).map(other -> draft().widget(other.place).get("id").getAsString()).collect(Collectors.toSet());
                widget.addProperty("id", IntStream.iterate(1, i -> i + 1).mapToObj(i -> "note_" + i).filter(id -> !taken.contains(id)).findFirst().orElseThrow());
                widget.addProperty("text", Component.translatable("marginalia.edit.new.note").getString());
            }
        }
        if (piece.canResize()) {
            widget.addProperty("width", NEW_PICTURE);
            widget.addProperty("height", NEW_PICTURE);
        }
        return widget;
    }

    private static JsonObject freshQuest() {
        JsonObject objectives = new JsonObject();
        objectives.add(Entry.TICK_OFF.id() + "_1", Entry.TICK_OFF.fresh(Component.translatable("marginalia.edit.new.entry").getString()));
        JsonObject quest = new JsonObject();
        quest.addProperty("title", Component.translatable("marginalia.edit.new.quest").getString());
        quest.add(Entry.OBJECTIVES, objectives);
        return quest;
    }

    private void insert(Draft.Place place, JsonObject widget) {
        insert(place, widget, null);
    }

    private void insert(Draft.Place place, JsonObject widget, JsonObject quest) {
        if (quest == null) {
            draft().insert(place, widget);
        } else {
            draft().insertQuest(place, widget, quest);
        }
        layOut();
        reselect(new Draft.Place(place.spread(), place.right(), Math.min(place.index(), draft().count(place.spread(), place.right()) - 1)));
        BookSounds.noteSticks();
    }

    private void insertPicture(Piece piece, JsonObject widget, int x, int y) {
        insertAround(piece, widget, x, y, widget.get("width").getAsInt() + 2 * ImageBlock.SIDE, widget.get("height").getAsInt() + ImageBlock.TOP + ImageBlock.BOTTOM);
    }

    private void insertAround(Piece piece, JsonObject widget, int x, int y, int width, int height) {
        boolean right = x >= Page.WIDTH;
        widget.add("at", json(keepOn(piece, right, new Spot(x - (right ? Page.WIDTH : 0) - width / 2, y - height / 2), width, height)));
        insert(new Draft.Place(spread, right, draft().count(spread, right)), widget);
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        int x = (int) minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()) - left;
        int y = (int) minecraft.mouseHandler.getScaledYPos(minecraft.getWindow()) - top;
        String namespace = Identifier.parse(chapter).getNamespace();
        List<Identifier> kept = new ArrayList<>();
        List<String> refused = new ArrayList<>();
        for (Path file : files) {
            try {
                kept.add(Pictures.keep(file, namespace));
            } catch (IOException | RuntimeException e) {
                Constants.LOG.warn("Can't use {} as a picture: {}", file, e.getMessage());
                refused.add(file.getFileName().toString());
            }
        }
        if (kept.isEmpty()) {
            say(Component.translatable("marginalia.edit.not_a_picture", String.join(", ", refused)));
            return;
        }
        Pictures.load(kept).thenRunAsync(() -> {
            place(kept, x, y);
            say(refused.isEmpty() ? Component.translatable("marginalia.edit.kept_picture", Pictures.packName(namespace))
                    : Component.translatable("marginalia.edit.not_a_picture", String.join(", ", refused)));
        }, minecraft);
    }

    private void place(List<Identifier> pictures, int x, int y) {
        layOut();
        Shown under = at(x, y);
        if (pictures.size() == 1 && under != null && under.piece == Piece.IMAGE) {
            JsonObject widget = draft().widget(under.place);
            Pictures.put(widget, pictures.getFirst().toString());
            draft().replace(under.place, null, widget);
            reselect(under.place);
            layOut();
            return;
        }
        for (int i = 0; i < pictures.size(); i++) {
            JsonObject widget = fresh(Piece.IMAGE);
            widget.addProperty("height", DROPPED_HEIGHT);
            Pictures.put(widget, pictures.get(i).toString());
            insertPicture(Piece.IMAGE, widget, x + i * FAN, y + i * FAN);
        }
    }

    private void drop(int x, int y) {
        int cornerX = x - held.gripX;
        int cornerY = y - held.gripY;
        if (!isOverBook(x, y)) {
            if (held.shown != null) {
                draft().remove(held.shown.place);
                select(null);
            }
            return;
        }
        if (!held.piece.isLoose()) {
            Draft.Place to = dropPlace(x, y);
            if (held.shown == null) {
                insert(to, fresh(held.piece), held.piece == Piece.QUEST ? freshQuest() : null);
                form.writeFirst();
            } else {
                reselect(draft().move(held.shown.place, to));
            }
            return;
        }
        int width = held.shown == null ? BUTTON : held.shown.width;
        int height = held.shown == null ? BUTTON : held.shown.height;
        boolean right = cornerX + width / 2 >= Page.WIDTH;
        Spot spot = keepOn(held.piece, right, new Spot(cornerX - (right ? Page.WIDTH : 0), cornerY), width, height);
        if (held.shown == null) {
            JsonObject widget = fresh(held.piece);
            if (held.piece == Piece.NOTE) {
                insertAround(held.piece, widget, x, y, Note.WIDTH, Note.HEIGHT);
            } else {
                insertPicture(held.piece, widget, x, y);
            }
            form.writeFirst();
        } else if (right == held.shown.place.right()) {
            draft().set(held.shown.place, "at", json(spot));
            draft().endStep();
        } else {
            reselect(draft().move(held.shown.place, new Draft.Place(spread, right, draft().count(spread, right)), json(spot)));
        }
        BookSounds.noteSticks();
    }

    private void reselect(Draft.Place place) {
        select(null);
        select(place);
    }

    private void stretch(int x, int y) {
        Shown piece = held.shown;
        int across = (x - held.fromX) * (draft().widget(piece.place).has("at") ? 1 : 2);
        int width = Math.clamp(held.width + across, SMALLEST_PICTURE, Spot.TEXT_WIDTH);
        int height = Math.clamp(held.height + y - held.fromY, SMALLEST_PICTURE, Page.HEIGHT);
        if (held.piece.keepsShape()) {
            height = Math.clamp(Math.round((float) width * held.height / held.width), 1, Page.HEIGHT);
        }
        JsonObject widget = draft().widget(piece.place);
        widget.add("width", new JsonPrimitive(width));
        widget.add("height", new JsonPrimitive(height));
        draft().replace(piece.place, held, widget);
    }

    private void use(Tool tool) {
        if (form != null) {
            form.finish();
        }
        if (!canUse(tool)) {
            return;
        }
        switch (tool) {
            case UNDO -> step(DONE, UNDONE, Draft::canUndo, Draft::undo);
            case REDO -> step(UNDONE, DONE, Draft::canRedo, Draft::redo);
            case ADD_PAGE -> {
                draft().addSpread(spread + 1);
                turnTo(spread + 1);
            }
            case REMOVE_PAGE -> {
                select(null);
                draft().removeSpread(spread);
                BookSounds.pageTurn();
            }
            case SAVE -> save();
            case CLOSE -> onClose();
        }
    }

    private Draft next(Deque<Draft> steps, Predicate<Draft> isPossible) {
        Set<Draft> here = Stream.concat(Stream.of(bookDraft()), chapters().stream().map(id -> draft(FileKind.CHAPTER, id))).collect(Collectors.toSet());
        return steps.stream().filter(draft -> here.contains(draft) && isPossible.test(draft)).findFirst().orElse(null);
    }

    private void step(Deque<Draft> from, Deque<Draft> to, Predicate<Draft> isPossible, Consumer<Draft> step) {
        Draft draft = next(from, isPossible);
        from.remove(draft);
        step.accept(draft);
        to.push(draft);
        if (draft == bookDraft()) {
            show(bookForm());
            return;
        }
        select(null);
        chapters().stream().filter(id -> !id.equals(chapter) && draft(FileKind.CHAPTER, id) == draft).findFirst().ifPresent(this::turnToChapter);
    }

    private static Stream<Source> unsaved() {
        return DRAFTS.entrySet().stream().filter(entry -> !entry.getValue().isSaved()).map(Map.Entry::getKey)
                .filter(source -> source.kind == FileKind.BOOK || !DRAFTS.get(source).isNew() || isInABook(source.id))
                .sorted(Comparator.comparing(Source::kind));
    }

    private static boolean isInABook(String chapter) {
        return DRAFTS.entrySet().stream().anyMatch(entry -> entry.getKey().kind == FileKind.BOOK && entry.getValue().names(Settings.CHAPTERS).contains(chapter));
    }

    private static void save() {
        saving = unsaved().findFirst().map(source -> DRAFTS.get(source).isNew() ? nameAfterTitle(source) : source).orElse(null);
        if (saving != null) {
            Draft draft = DRAFTS.get(saving);
            SavePayload.split(saving.kind, saving.id, draft.basedOn(), draft.json().toString()).forEach(Services.NETWORK::toServer);
        }
    }

    private static Source nameAfterTitle(Source source) {
        Draft draft = DRAFTS.get(source);
        String title = draft.json().get("title").getAsString().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        if (title.isEmpty()) {
            return source;
        }
        String wanted = source.id.substring(0, source.id.lastIndexOf('/') + 1) + title;
        Source named = new Source(source.kind, wanted);
        for (int i = 2; !named.equals(source) && (named.text() != null || DRAFTS.containsKey(named)); i++) {
            named = new Source(source.kind, wanted + "_" + i);
        }
        if (named.equals(source)) {
            return source;
        }
        DRAFTS.remove(source);
        DRAFTS.put(named, draft);
        for (Map.Entry<Source, Draft> entry : DRAFTS.entrySet()) {
            if (entry.getKey().kind == FileKind.BOOK) {
                entry.getValue().replaceEverywhere(Settings.CHAPTERS, source.id, named.id);
            }
        }
        if (current() instanceof EditScreen screen) {
            screen.renamed(source.id, named.id);
        }
        return named;
    }

    private void renamed(String from, String to) {
        if (from.equals(cutFrom)) {
            cutFrom = to;
        }
        if (from.equals(chapter)) {
            EditForm open = form;
            Draft.Place place = selected;
            select(null);
            chapter = to;
            if (place != null) {
                select(place);
            } else if (open != null) {
                show(open.parent() == null ? bookForm() : bookForm().chapter(to));
            }
        }
        drawn = null;
    }

    private void turnTo(int to) {
        if (to >= 0 && to < draft().spreads() && to != spread) {
            select(null);
            spread = to;
            BookSounds.pageTurn();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        if (isOverForm(event.x(), event.y())) {
            form = form.click((int) event.x() - formX(), (int) event.y() - formY(), event.hasShiftDown());
            if (!chapter.equals(form.chapter()) && chapters().contains(form.chapter())) {
                turnToChapter(form.chapter());
            }
            return true;
        }
        if (form != null) {
            form.finish();
        }
        layOut();
        int x = (int) event.x() - left;
        int y = (int) event.y() - top;
        Tool tool = toolAt(event.x(), event.y());
        Piece fresh = trayAt(event.x(), event.y());
        String tab = tabAt(x, y);
        Shown chosen = selectedPiece();
        Shown pressed = chosen != null && chosen.isOverHandle(x, y) ? chosen : at(x, y);
        if (tool != null) {
            use(tool);
        } else if (fresh != null) {
            hold(new Held(fresh, null, BUTTON / 2, BUTTON / 2, x, y, false, 0, 0));
        } else if (tab != null && tab.equals(chapter)) {
            show(bookForm().chapter(tab));
        } else if (tab != null) {
            select(null);
            turnToChapter(tab);
        } else if (BookScreen.isOverIndexTab(x, y)) {
            show(bookForm());
        } else if (isOverNewChapter(x, y)) {
            turnToChapter(addChapter());
            show(bookForm().chapter(chapter));
            form.writeFirst();
        } else if (pressed != null) {
            boolean resizing = problem == null && pressed == chosen && pressed.isOverHandle(x, y);
            select(pressed.place);
            JsonObject widget = draft().widget(pressed.place);
            hold(new Held(pressed.piece, pressed, x - pressed.x, y - pressed.y, x, y, resizing,
                    resizing ? widget.get("width").getAsInt() : 0, resizing ? widget.get("height").getAsInt() : 0));
        } else {
            select(null);
        }
        return true;
    }

    private void hold(Held held) {
        this.held = held;
        moved = false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (held == null) {
            if (form != null) {
                form.drag((int) event.x() - formX(), (int) event.y() - formY());
            }
            return true;
        }
        int x = (int) event.x() - left;
        int y = (int) event.y() - top;
        moved |= Math.max(Math.abs(x - held.fromX), Math.abs(y - held.fromY)) >= BookScreen.DRAG_START;
        if (moved && held.resizing) {
            stretch(x, y);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (held == null) {
            if (form != null) {
                form.release();
            }
            return super.mouseReleased(event);
        }
        if (moved && !held.resizing) {
            drop((int) event.x() - left, (int) event.y() - top);
        } else if (held.shown == null) {
            say(Component.translatable("marginalia.edit.drag", label(held.piece)));
        }
        draft().endStep();
        held = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (isOverForm(x, y)) {
            form.scroll(scrollY);
        } else if (held == null) {
            turnTo(spread - (int) Math.signum(scrollY));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (held != null) {
            return true;
        }
        if (event.hasControlDownWithQuirk() && shortcut(event)) {
            return true;
        }
        if (form != null && form.isTyping()) {
            form.key(event);
            return true;
        }
        switch (event.key()) {
            case InputConstants.KEY_ESCAPE -> {
                if (form != null && form.parent() != null) {
                    form = form.parent();
                } else if (form != null) {
                    select(null);
                } else {
                    onClose();
                }
            }
            case InputConstants.KEY_DELETE, InputConstants.KEY_BACKSPACE -> {
                if (form != null && form.parent() != null) {
                    form = form.removeEntry();
                } else if (selected != null) {
                    draft().remove(selected);
                    select(null);
                }
            }
            case InputConstants.KEY_LEFT -> nudge(-1, 0);
            case InputConstants.KEY_RIGHT -> nudge(1, 0);
            case InputConstants.KEY_UP -> nudge(0, -1);
            case InputConstants.KEY_DOWN -> nudge(0, 1);
            case InputConstants.KEY_PAGEUP -> turnTo(spread - 1);
            case InputConstants.KEY_PAGEDOWN -> turnTo(spread + 1);
            default -> {
                return super.keyPressed(event);
            }
        }
        return true;
    }

    private boolean shortcut(KeyEvent event) {
        boolean typing = form != null && form.isTyping();
        switch (event.key()) {
            case InputConstants.KEY_Z -> use(event.hasShiftDown() ? Tool.REDO : Tool.UNDO);
            case InputConstants.KEY_Y -> use(Tool.REDO);
            case InputConstants.KEY_S -> use(Tool.SAVE);
            case InputConstants.KEY_C, InputConstants.KEY_X -> {
                if (typing || selected == null) {
                    return false;
                }
                copied = draft().widget(selected);
                copiedQuest = Piece.of(copied) == Piece.QUEST ? draft().get(draft().settings(selected)).getAsJsonObject().deepCopy() : null;
                cutFrom = null;
                if (event.key() == InputConstants.KEY_X) {
                    cutFrom = chapter;
                    draft().cut(selected);
                    select(null);
                }
            }
            case InputConstants.KEY_V -> {
                if (typing || copied == null) {
                    return false;
                }
                paste();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void paste() {
        JsonObject widget = copied.deepCopy();
        if (widget.has("id")) {
            widget.add("id", fresh(Piece.NOTE).get("id"));
        }
        JsonObject quest = copiedQuest;
        if (quest != null) {
            String name = widget.get("quest").getAsString();
            if (chapter.equals(cutFrom) && draft().questsWithoutPage().contains(name)) {
                quest = null;
            } else if (draft().names(Draft.QUESTS).contains(name)) {
                widget.addProperty("quest", draft().freeName(Draft.QUESTS, name));
            }
            if (cutFrom != null && !chapter.equals(cutFrom) && draft(FileKind.CHAPTER, cutFrom) != null) {
                draft(FileKind.CHAPTER, cutFrom).dropQuest(name);
            }
        }
        boolean right = selected != null && selected.right();
        insert(new Draft.Place(spread, right, selected == null ? draft().count(spread, right) : selected.index() + 1), widget, quest);
    }

    private void nudge(int x, int y) {
        Shown piece = selectedPiece();
        if (piece == null) {
            turnTo(spread + x);
        } else if (draft().widget(piece.place).has("at")) {
            int side = piece.place.right() ? Page.WIDTH : 0;
            draft().set(piece.place, "at", json(keepOn(piece.piece, piece.place.right(), new Spot(piece.x - side + x, piece.y + y), piece.width, piece.height)));
        }
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (form != null && form.isTyping()) {
            form.type(event);
        }
        return true;
    }

    @Override
    public void onClose() {
        PageRef page = ClientLibrary.source(FileKind.CHAPTER, chapter) == null ? PageRef.INDEX : new PageRef(chapter, draft().spreadId(Math.min(spread, draft().spreads() - 1)));
        book.show();
        book.turnTo(page);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }
}
