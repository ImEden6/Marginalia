package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Contents;
import com.mervyn.marginalia.core.Curl;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.core.PageTurner;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.item.ModItems;
import com.mervyn.marginalia.network.AskToEditPayload;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.recipe.RecipeViewer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BookScreen extends CanvasScreen {

    private static final Identifier COVER = Constants.id("book/cover");
    private static final Identifier COVER_TO_DYE = Constants.id("book/cover_to_dye");
    private static final Identifier PATCH = Constants.id("book/patch");
    private static final Identifier TAB = Constants.id("book/tab_index");
    private static final Identifier TAB_HOVERED = Constants.id("book/tab_index_hovered");
    private static final Identifier[] LEFT_PAGES = {Constants.id("book/page_left_0"), Constants.id("book/page_left_1"), Constants.id("book/page_left_2")};
    private static final Identifier[] RIGHT_PAGES = {Constants.id("book/page_right_0"), Constants.id("book/page_right_1"), Constants.id("book/page_right_2")};
    public static final int COVER_WIDTH = 320;
    static final int COVER_HEIGHT = 240;
    private static final int PATCH_X = 146;
    private static final int PATCH_Y = 4;
    private static final int EDGE = 12;
    private static final int CORNER = 26;
    private static final int LONGEST_FRAME = 50;
    private static final int TAB_WIDTH = 18;
    private static final int TAB_HEIGHT = 17;
    private static final int TAB_X = -15;
    private static final int TAB_Y = 16;
    static final int CHAPTER_TABS_Y = 24;
    static final int CHAPTER_TABS_X = 2 * Page.WIDTH - 3;
    private static final Identifier PENCIL = Constants.id("edit/pencil");
    private static final int PENCIL_X = 2 * Page.WIDTH - 52;
    private static final int PENCIL_SHOWN = 20;
    private static final int WHEEL_REST = 200;
    static final int DRAG_START = 3;
    private static final double CLOSEST_GRIP = 0.5;
    static final int AWAY = Integer.MIN_VALUE / 2;

    private static final Map<String, PageRef> LAST_OPENED = new HashMap<>();

    private final String bookId;
    private final HeldJournal journal;
    private final NoteEditor editor;
    private Book book;
    private Contents contents;
    private List<Page> index;
    private final Map<Integer, List<Page>> spreads = new HashMap<>();
    private final Moments moments = new Moments();
    private final IndexFilter filter = new IndexFilter();
    private final CornerLift leftCorner = new CornerLift(false);
    private final CornerLift rightCorner = new CornerLift(true);
    private PageTurner turner;
    private ChapterTabs tabs;
    private StickyNotes notes;
    private Ribbons ribbons;
    private int revision = -1;
    private long lastFrame;
    private int left;
    private int top;
    private int heldKey;
    private int pressed;
    private double pressX;
    private float grip;
    private boolean dragged;
    private ItemStack pressedItem = ItemStack.EMPTY;
    private boolean comingBack;
    private double wheel;
    private long lastWheel;

    private BookScreen(String bookId, Component title, int slot) {
        super(title);
        this.bookId = bookId;
        journal = new HeldJournal(slot);
        editor = new NoteEditor(font, journal);
    }

    public static void open(int slot) {
        Player player = Minecraft.getInstance().player;
        Library library = ClientLibrary.library();
        String id = JournalItem.book(player.getInventory().getItem(slot), library);
        if (id != null && library.books().containsKey(id)) {
            new BookScreen(id, TextBlock.styled(library.books().get(id).title()), slot).show();
        } else {
            player.sendOverlayMessage(id == null
                    ? Component.translatable("marginalia.no_book")
                    : Component.translatable("marginalia.unknown_book", id));
        }
    }

    static boolean isOpen() {
        return current() instanceof BookScreen || current() instanceof EditScreen;
    }

    String bookId() {
        return bookId;
    }

    PageRef shownPage() {
        return contents.pages().get(turner.target());
    }

    void edit(EditScreen editing) {
        comingBack = true;
        editing.show();
        comingBack = false;
    }

    void turnTo(PageRef page) {
        int spread = contents.find(page);
        if (spread >= 0) {
            turner.reset(contents.size(), spread);
        }
    }

    static void drawCover(PageCanvas canvas, int width, int height, Book book) {
        int x = (width - COVER_WIDTH) / 2;
        int y = (height - COVER_HEIGHT) / 2;
        canvas.sprite(COVER, x, y, COVER_WIDTH, COVER_HEIGHT);
        if (!book.coverColour().isEmpty()) {
            canvas.tinted(COVER_TO_DYE, x, y, COVER_WIDTH, COVER_HEIGHT, Ink.ink().dyed(book.coverColour()));
        }
        ItemStack patch = SewnPatch.item(book);
        if (!patch.isEmpty()) {
            canvas.sprite(PATCH, x + PATCH_X, y + PATCH_Y, 28, 24);
            canvas.item(patch, x + PATCH_X + 6, y + PATCH_Y + 4);
        }
    }

    static void drawPaper(PageCanvas canvas, int spread, boolean right) {
        canvas.sprite((right ? RIGHT_PAGES : LEFT_PAGES)[spread % 3], 0, 0, Page.WIDTH, Page.HEIGHT);
    }

    static void drawIndexTab(PageCanvas canvas, int x, int y, Component tooltip) {
        boolean hovered = isOverIndexTab(x, y);
        canvas.sprite(hovered ? TAB_HOVERED : TAB, TAB_X, TAB_Y, TAB_WIDTH, TAB_HEIGHT);
        if (hovered) {
            canvas.handCursor();
            canvas.tooltip(tooltip);
        }
    }

    static boolean isOverIndexTab(int x, int y) {
        return x >= TAB_X && x < 0 && y >= TAB_Y && y < TAB_Y + TAB_HEIGHT;
    }

    private boolean canEdit() {
        return minecraft.player.canUseGameMasterBlocks();
    }

    private boolean isOverPencil(double x, double y) {
        return canEdit() && x >= left + PENCIL_X && x < left + PENCIL_X + 16 && y >= top - PENCIL_SHOWN && y < top;
    }

    @Override
    public void added() {
        if (turner == null) {
            BookSounds.open();
        }
    }

    @Override
    protected void init() {
        left = width / 2 - Page.WIDTH;
        top = (height - Page.HEIGHT) / 2;
        lastFrame = Util.getMillis();
        refresh();
    }

    private void refresh() {
        Library library = ClientLibrary.library();
        book = library.books().get(bookId);
        if (book == null) {
            onClose();
            return;
        }
        index = writer().index(book, filter, this::refresh);
        Contents fresh = Contents.of(library, book, index.size() / 2, ClientLibrary::progress);
        spreads.clear();
        revision = ClientLibrary.revision();
        tabs = new ChapterTabs(library, book, chapter -> fresh.find(new PageRef(chapter, "")) >= 0);
        int spread = contents == null ? Math.max(0, fresh.find(LAST_OPENED.getOrDefault(bookId, PageRef.INDEX))) : fresh.nearest(contents, turner.target());
        if (turner == null) {
            turner = new PageTurner(fresh.size(), spread, ClientConfig.turnMillis());
        } else if (!fresh.equals(contents)) {
            turner.reset(fresh.size(), spread);
        }
        contents = fresh;
        notes = new StickyNotes(font, journal, editor, contents, TAB_Y + TAB_HEIGHT + StickyNotes.FLAGS_BELOW, CHAPTER_TABS_Y + tabs.bottom() + StickyNotes.FLAGS_BELOW,
                (page, target) -> open(PageRef.parse(target, page.chapter())));
        ribbons = new Ribbons(journal, contents, title);
    }

    private PageWriter writer() {
        return new PageWriter(font, ClientLibrary.library(), moments, this::open);
    }

    private void open(PageRef ref) {
        int spread = contents.find(ref);
        if (spread >= 0) {
            turner.goTo(spread);
        }
    }

    private Page page(int spread, boolean right) {
        int side = right ? 1 : 0;
        if (spread < index.size() / 2) {
            return index.get(spread * 2 + side);
        }
        return spreads.computeIfAbsent(spread, at -> {
            PageRef ref = contents.pages().get(at);
            List<Page> pages = writer().spread(ref);
            if (pages.stream().anyMatch(Page::isOverfull)) {
                Constants.LOG.warn("{}#{} has more on a page than fits", ref.chapter(), ref.spread());
            }
            return pages;
        }).get(side);
    }

    @Override
    protected void draw(PageCanvas canvas, int screenX, int screenY) {
        if (!journal.isStillThere(bookId)) {
            onClose();
            return;
        }
        int mouseX = editor.isOpen() ? AWAY : screenX;
        int mouseY = editor.isOpen() ? AWAY : screenY;
        if (revision != ClientLibrary.revision()) {
            refresh();
            if (contents == null || !ClientLibrary.library().books().containsKey(bookId)) {
                return;
            }
        }
        long now = Util.getMillis();
        float elapsed = Math.min(now - lastFrame, LONGEST_FRAME);
        lastFrame = now;
        switch (turner.advance(elapsed)) {
            case TURN -> BookSounds.pageTurn();
            case RIFFLE -> BookSounds.riffle();
            case NONE -> {
            }
        }
        boolean still = turner.isStill();
        moments.frame(now, still);

        drawCover(canvas, width, height, book);
        drawTabs(canvas, mouseX, mouseY, false);
        if (canEdit()) {
            boolean overPencil = isOverPencil(mouseX, mouseY);
            canvas.sprite(PENCIL, left + PENCIL_X, top - PENCIL_SHOWN - (overPencil ? 2 : 0), 16, 28);
            if (overPencil) {
                canvas.handCursor();
                canvas.tooltip(Component.translatable("marginalia.edit"));
            }
        }
        canvas.push();
        canvas.move(left, top);
        ribbons.draw(canvas, turner.target(), notes.isHeld() ? null : ribbons.at(mouseX - left, mouseY - top));
        notes.drawBehind(canvas, turner.target(), mouseX - left, mouseY - top);
        canvas.pop();
        int hoverX = still && !notes.isHeld() ? mouseX : AWAY;
        drawPage(canvas, turner.startsForward() ? turner.nearSpread() : turner.farSpread(), false, left, hoverX, mouseY);
        drawPage(canvas, turner.startsForward() ? turner.farSpread() : turner.nearSpread(), true, left + Page.WIDTH, hoverX, mouseY);
        drawTabs(canvas, mouseX, mouseY, true);
        Paper hovered = still && !notes.isHeld() ? notes.at(turner.target(), mouseX - left, mouseY - top) : null;
        if (hovered != null) {
            canvas.handCursor();
            if (hovered.note() != null && !journal.wrote(hovered.note())) {
                canvas.tooltip(Component.translatable("marginalia.note.writer", hovered.note().name()));
            }
        }
        int corner = still && hovered == null && !notes.isHeld() ? cornerAt(mouseX, mouseY) : 0;
        drawCorner(canvas, leftCorner, corner < 0 && turner.target() > 0, elapsed, still);
        drawCorner(canvas, rightCorner, corner > 0 && turner.target() < contents.size() - 1, elapsed, still);
        if (turner.isHeld()) {
            canvas.dragCursor();
        }
        if (!still) {
            new LeafPainter(canvas, left + Page.WIDTH, top, height, (spread, right) -> drawPage(canvas, spread, right, AWAY, 0)).draw(turner.leaves());
        }
        canvas.push();
        canvas.move(left, top);
        notes.drawHeld(canvas, mouseX - left, mouseY - top);
        canvas.pop();
        if (editor.isOpen()) {
            editor.draw(canvas, width, height, screenX, screenY);
        }
    }

    private void drawCorner(PageCanvas canvas, CornerLift corner, boolean hovered, float elapsed, boolean still) {
        if (!still) {
            corner.drop();
            return;
        }
        corner.move(hovered, elapsed);
        corner.draw(canvas, left, top);
        if (hovered) {
            canvas.handCursor();
        }
    }

    private void drawTabs(PageCanvas canvas, int mouseX, int mouseY, boolean overPages) {
        if (!overPages) {
            canvas.push();
            canvas.move(left, top);
            drawIndexTab(canvas, mouseX - left, mouseY - top, Component.translatable("marginalia.index"));
            canvas.pop();
        }
        canvas.push();
        canvas.move(left + CHAPTER_TABS_X, top + CHAPTER_TABS_Y);
        tabs.draw(canvas, mouseX - left - CHAPTER_TABS_X, mouseY - top - CHAPTER_TABS_Y, contents.pages().get(turner.target()).chapter(), overPages);
        canvas.pop();
    }

    private void drawPage(PageCanvas canvas, int spread, boolean right, int x, int mouseX, int mouseY) {
        canvas.push();
        canvas.move(x, top);
        drawPage(canvas, spread, right, mouseX - x, mouseY - top);
        canvas.pop();
    }

    private void drawPage(PageCanvas canvas, int spread, boolean right, int mouseX, int mouseY) {
        drawPaper(canvas, spread, right);
        page(spread, right).draw(canvas, mouseX, mouseY);
        Component number = Component.literal(String.valueOf(spread * 2 + (right ? 2 : 1)));
        canvas.text(number.getVisualOrderText(), (Page.WIDTH - font.width(number)) / 2, Page.HEIGHT - 15, Ink.ink().faded());
        notes.draw(canvas, spread, right, mouseX, mouseY);
    }

    private int cornerAt(double x, double y) {
        if (y < top || y >= top + Page.HEIGHT) {
            return 0;
        }
        int reach = y >= top + Page.HEIGHT - CORNER ? CORNER : EDGE;
        if (x >= left && x < left + reach) {
            return -1;
        }
        return x >= left + 2 * Page.WIDTH - reach && x < left + 2 * Page.WIDTH ? 1 : 0;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean rightClick = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT && !rightClick) {
            return super.mouseClicked(event, doubleClick);
        }
        if (editor.isOpen()) {
            if (!rightClick) {
                editor.click(event.x(), event.y(), width, height, event.hasShiftDown());
            }
            return true;
        }
        ItemStack item = itemAt(event.x(), event.y());
        if (!item.isEmpty() && RecipeViewer.isThere() && (rightClick || !wantsClick(event.x(), event.y()))) {
            if (rightClick) {
                lookUp(item, true);
            } else {
                pressedItem = item;
                press(event.x(), event.x() >= left + Page.WIDTH, false);
            }
            return true;
        }
        if (rightClick) {
            return super.mouseClicked(event, doubleClick);
        }
        int x = (int) event.x() - left;
        int y = (int) event.y() - top;
        int corner = cornerAt(event.x(), event.y());
        Paper paper = turner.isReadable() ? notes.at(turner.target(), x, y) : null;
        String ribbon = ribbons.at(x, y);
        int flagged = notes.flagTarget(turner.target(), x, y);
        String chapter = tabs.at((int) event.x() - left - CHAPTER_TABS_X, (int) event.y() - top - CHAPTER_TABS_Y);
        if (isOverPencil(event.x(), event.y())) {
            Services.NETWORK.toServer(new AskToEditPayload());
        } else if (chapter != null) {
            open(new PageRef(chapter, ""));
        } else if (isOverIndexTab(x, y)) {
            open(PageRef.INDEX);
        } else if (paper != null) {
            if (!paper.follow(x - (paper.right() ? Page.WIDTH : 0), y)) {
                notes.press(paper, x, y);
            }
        } else if (StickyNotes.isOverPad(x, y)) {
            notes.tearOff(contents.pages().get(turner.target()), x, y);
        } else if (ribbon != null) {
            ribbons.click(ribbon, turner.target(), turner::goTo);
        } else if (flagged >= 0) {
            turner.goTo(flagged);
        } else if (isOverPages(event.x(), event.y())) {
            boolean right = event.x() >= left + Page.WIDTH;
            boolean clicked = corner == 0 && turner.isReadable()
                    && page(turner.target(), right).click((int) event.x() - (right ? left + Page.WIDTH : left), (int) event.y() - top);
            if (!clicked) {
                press(event.x(), right, corner != 0);
            }
        }
        return true;
    }

    private void lookUp(ItemStack item, boolean uses) {
        pressedItem = ItemStack.EMPTY;
        pressed = 0;
        comingBack = true;
        RecipeViewer.show(item, uses);
        comingBack = false;
    }

    private ItemStack itemAt(double mouseX, double mouseY) {
        int x = (int) mouseX - left;
        int y = (int) mouseY - top;
        if (notes.isHeld() || !turner.isReadable() || !isOverPages(mouseX, mouseY) || cornerAt(mouseX, mouseY) != 0 || notes.at(turner.target(), x, y) != null || StickyNotes.isOverPad(x, y)) {
            return ItemStack.EMPTY;
        }
        boolean right = x >= Page.WIDTH;
        return page(turner.target(), right).itemAt(right ? x - Page.WIDTH : x, y);
    }

    private boolean wantsClick(double mouseX, double mouseY) {
        boolean right = mouseX >= left + Page.WIDTH;
        return page(turner.target(), right).wantsClick((int) mouseX - (right ? left + Page.WIDTH : left), (int) mouseY - top);
    }

    private void press(double x, boolean right, boolean atEdge) {
        pressed = right ? 1 : -1;
        pressX = x;
        dragged = false;
        double reach = Math.abs(x - left - Page.WIDTH) / Page.WIDTH;
        grip = (float) Math.clamp(reach, CLOSEST_GRIP, 1);
        if (atEdge && !turner.grab(pressed)) {
            if (right) {
                turner.next();
            } else {
                turner.previous();
            }
            pressed = 0;
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (editor.isOpen()) {
            editor.drag(event.x(), event.y(), width, height);
            return true;
        }
        if (notes.isHeld()) {
            notes.drag((int) event.x() - left, (int) event.y() - top);
            return true;
        }
        if (pressed == 0) {
            return super.mouseDragged(event, dx, dy);
        }
        float inward = (float) (pressX - event.x()) * pressed;
        if (!dragged && inward > DRAG_START) {
            dragged = true;
            if (!turner.isHeld() && !turner.grab(pressed)) {
                if (ClientConfig.turnMillis() == 0) {
                    turner.goTo(turner.target() + pressed);
                }
                pressed = 0;
            }
        }
        if (dragged) {
            turner.hold(Curl.progressAt(grip * Page.WIDTH - inward, grip, Page.WIDTH, Curl.STRIPS));
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (notes.isHeld()) {
            Note picked = notes.letGo(turner.target(), (int) event.x() - left, (int) event.y() - top);
            if (picked != null) {
                editor.open(picked, left + (picked.right() ? Page.WIDTH : 0) + picked.spot().x(), top + picked.spot().y());
            }
            return true;
        }
        if (!pressedItem.isEmpty() && !dragged) {
            lookUp(pressedItem, false);
            return true;
        }
        pressedItem = ItemStack.EMPTY;
        if (pressed != 0 && turner.isHeld()) {
            if (dragged) {
                turner.letGo();
            } else {
                turner.push();
            }
        }
        pressed = 0;
        return super.mouseReleased(event);
    }

    private boolean isOverPages(double x, double y) {
        return x >= left && x < left + 2 * Page.WIDTH && y >= top && y < top + Page.HEIGHT;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (editor.isOpen()) {
            return true;
        }
        long now = Util.getMillis();
        if (now - lastWheel > WHEEL_REST || wheel * scrollY < 0) {
            wheel = 0;
        }
        lastWheel = now;
        wheel += scrollY;
        while (wheel <= -1) {
            turner.next();
            wheel++;
        }
        while (wheel >= 1) {
            turner.previous();
            wheel--;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (editor.isOpen()) {
            editor.key(event);
            return true;
        }
        if (event.key() == heldKey && !turner.canRepeat()) {
            return true;
        }
        heldKey = event.key();
        if (minecraft.options.keyInventory.matches(event)) {
            onClose();
            return true;
        }
        switch (event.key()) {
            case InputConstants.KEY_RIGHT, InputConstants.KEY_PAGEDOWN -> turner.next();
            case InputConstants.KEY_LEFT, InputConstants.KEY_PAGEUP -> turner.previous();
            case InputConstants.KEY_HOME -> open(PageRef.INDEX);
            default -> {
                if (minecraft.options.keyRight.matches(event)) {
                    turner.next();
                } else if (minecraft.options.keyLeft.matches(event)) {
                    turner.previous();
                } else {
                    return super.keyPressed(event);
                }
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (editor.isOpen()) {
            editor.type(event);
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        heldKey = 0;
        return super.keyReleased(event);
    }

    @Override
    public void removed() {
        editor.close();
        if (!comingBack) {
            BookSounds.close();
        }
        if (contents != null) {
            LAST_OPENED.put(bookId, contents.pages().get(turner.target()));
        }
        if (!comingBack && minecraft.gameMode != null && minecraft.player.getUseItem().is(ModItems.JOURNAL.get())) {
            minecraft.gameMode.releaseUsingItem(minecraft.player);
        }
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
