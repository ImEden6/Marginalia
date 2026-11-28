package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Contents;
import com.mervyn.marginalia.core.Curl;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.core.PageTurner;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BookScreen extends CanvasScreen {

    private static final Identifier COVER = Constants.id("book/cover");
    private static final Identifier PAGE_LEFT = Constants.id("book/page_left");
    private static final Identifier PAGE_RIGHT = Constants.id("book/page_right");
    private static final Identifier SHADE = Constants.id("book/shade");
    private static final Identifier SHADOW_LEFT = Constants.id("book/shadow_left");
    private static final Identifier SHADOW_RIGHT = Constants.id("book/shadow_right");
    private static final Identifier TAB = Constants.id("book/tab_index");
    private static final Identifier TAB_HOVERED = Constants.id("book/tab_index_hovered");
    private static final int COVER_MARGIN = 6;
    private static final int EDGE = 12;
    private static final int CORNER = 26;
    private static final int STRIPS = 24;
    private static final int LONGEST_FRAME = 50;
    private static final int SHADOW = 24;
    private static final int TAB_WIDTH = 16;
    private static final int TAB_HEIGHT = 20;
    private static final int TAB_Y = 14;

    private static final Map<String, PageRef> LAST_OPENED = new HashMap<>();

    private final String bookId;
    private Contents contents;
    private List<Page> index;
    private final Map<Integer, List<Page>> spreads = new HashMap<>();
    private PageTurner turner;
    private int revision = -1;
    private long lastFrame;
    private int left;
    private int top;

    private BookScreen(String bookId, Component title) {
        super(title);
        this.bookId = bookId;
    }

    public static void open(Identifier bookId) {
        Minecraft minecraft = Minecraft.getInstance();
        Map<String, Book> books = ClientLibrary.library().books();
        String id = bookId != null ? bookId.toString() : books.size() == 1 ? books.keySet().iterator().next() : "";
        if (books.containsKey(id)) {
            new BookScreen(id, TextBlock.styled(books.get(id).title())).show();
        } else if (minecraft.player != null) {
            minecraft.player.sendOverlayMessage(id.isEmpty()
                    ? Component.translatable("marginalia.no_book")
                    : Component.translatable("marginalia.unknown_book", id));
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
        Book book = library.books().get(bookId);
        if (book == null) {
            onClose();
            return;
        }
        PageRef here = contents == null
                ? LAST_OPENED.getOrDefault(bookId, PageRef.INDEX)
                : contents.pages().get(turner.target());
        index = writer().index(book);
        Contents fresh = Contents.of(library, book, index.size() / 2);
        spreads.clear();
        revision = ClientLibrary.revision();
        int spread = Math.max(0, fresh.find(here));
        if (turner == null) {
            turner = new PageTurner(fresh.size(), spread, ClientConfig.turnMillis());
        } else if (!fresh.equals(contents)) {
            turner.reset(fresh.size(), spread);
        }
        contents = fresh;
    }

    private PageWriter writer() {
        return new PageWriter(font, ClientLibrary.library(), this::open);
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
        return spreads.computeIfAbsent(spread, at -> writer().spread(contents.pages().get(at))).get(side);
    }

    @Override
    protected void draw(PageCanvas canvas, int mouseX, int mouseY) {
        if (revision != ClientLibrary.revision()) {
            refresh();
            if (contents == null || !ClientLibrary.library().books().containsKey(bookId)) {
                return;
            }
        }
        long now = Util.getMillis();
        turner.hover(cornerAt(mouseX, mouseY));
        if (turner.advance(Math.min(now - lastFrame, LONGEST_FRAME))) {
            playPageTurn();
        }
        lastFrame = now;

        boolean overTab = isOverTab(mouseX, mouseY);
        canvas.sprite(overTab ? TAB_HOVERED : TAB, left - TAB_WIDTH, top + TAB_Y, TAB_WIDTH, TAB_HEIGHT);
        if (overTab) {
            canvas.handCursor();
            canvas.tooltip(Component.translatable("marginalia.index"));
        }
        canvas.sprite(COVER, left - COVER_MARGIN, top - COVER_MARGIN, 2 * (Page.WIDTH + COVER_MARGIN), Page.HEIGHT + 2 * COVER_MARGIN);
        int hoverX = turner.settled() ? mouseX : Integer.MIN_VALUE / 2;
        int before = Math.min(turner.from(), turner.to());
        int after = Math.max(turner.from(), turner.to());
        drawFlat(canvas, before, false, hoverX, mouseY);
        drawFlat(canvas, after, true, hoverX, mouseY);
        if (before != after) {
            drawLeaf(canvas, before, after);
        }
        if (cornerAt(mouseX, mouseY) != 0) {
            canvas.handCursor();
        }
    }

    private void drawFlat(PageCanvas canvas, int spread, boolean right, int mouseX, int mouseY) {
        int x = right ? left + Page.WIDTH : left;
        canvas.push();
        canvas.move(x, top);
        drawPage(canvas, spread, right, mouseX - x, mouseY - top);
        canvas.pop();
    }

    private void drawPage(PageCanvas canvas, int spread, boolean right, int mouseX, int mouseY) {
        canvas.sprite(right ? PAGE_RIGHT : PAGE_LEFT, 0, 0, Page.WIDTH, Page.HEIGHT);
        page(spread, right).draw(canvas, mouseX, mouseY);
        Component number = Component.literal(String.valueOf(spread * 2 + (right ? 2 : 1)));
        canvas.text(number.getVisualOrderText(), (Page.WIDTH - font.width(number)) / 2, Page.HEIGHT - 15, Ink.FADED);
    }

    private void drawLeaf(PageCanvas canvas, int before, int after) {
        Curl curl = Curl.of(turner.progress(), turner.to() > turner.from(), Page.WIDTH, STRIPS);
        int spine = left + Page.WIDTH;
        float step = (float) Page.WIDTH / STRIPS;
        drawShadow(canvas, spine, curl);
        for (int i = 0; i < STRIPS; i++) {
            boolean front = curl.x()[i + 1] >= curl.x()[i];
            float from = spine + Math.min(curl.x()[i], curl.x()[i + 1]);
            float to = spine + Math.max(curl.x()[i], curl.x()[i + 1]);
            int clipLeft = Math.round(from);
            int clipRight = Math.round(to);
            if (clipLeft == clipRight) {
                continue;
            }
            float scale = (curl.scale()[i] + curl.scale()[i + 1]) / 2;
            float squeeze = (to - from) / step;
            float source = front ? i * step : Page.WIDTH - (i + 1) * step;
            float y = top + Page.HEIGHT / 2F * (1 - scale);
            canvas.clip(clipLeft, 0, clipRight, height);
            canvas.push();
            canvas.move(from - source * squeeze, y);
            canvas.stretch(squeeze, scale);
            drawPage(canvas, front ? before : after, front, Integer.MIN_VALUE / 2, 0);
            canvas.sprite(SHADE, 0, 0, Page.WIDTH, Page.HEIGHT, 0.45F * curl.shade()[i]);
            canvas.pop();
            canvas.unclip();
        }
    }

    private void drawShadow(PageCanvas canvas, int spine, Curl curl) {
        int edge = spine;
        int farEdge = spine;
        for (float x : curl.x()) {
            edge = Math.max(edge, Math.round(spine + x));
            farEdge = Math.min(farEdge, Math.round(spine + x));
        }
        int right = Math.min(SHADOW, spine + Page.WIDTH - edge);
        if (right > 0) {
            canvas.sprite(SHADOW_RIGHT, edge, top, right, Page.HEIGHT, 0.6F);
        }
        int leftWidth = Math.min(SHADOW, farEdge - left);
        if (leftWidth > 0 && farEdge < spine) {
            canvas.sprite(SHADOW_LEFT, farEdge - leftWidth, top, leftWidth, Page.HEIGHT, 0.6F);
        }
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

    private boolean isOverTab(double x, double y) {
        return x >= left - TAB_WIDTH && x < left && y >= top + TAB_Y && y < top + TAB_Y + TAB_HEIGHT;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        int corner = cornerAt(event.x(), event.y());
        if (isOverTab(event.x(), event.y())) {
            open(PageRef.INDEX);
        } else if (corner > 0) {
            turner.next();
        } else if (corner < 0) {
            turner.previous();
        } else if (turner.settled()) {
            boolean right = event.x() >= left + Page.WIDTH;
            return page(turner.from(), right).click((int) event.x() - (right ? left + Page.WIDTH : left), (int) event.y() - top);
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY < 0) {
            turner.next();
        } else if (scrollY > 0) {
            turner.previous();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_RIGHT, InputConstants.KEY_D, InputConstants.KEY_PAGEDOWN -> turner.next();
            case InputConstants.KEY_LEFT, InputConstants.KEY_A, InputConstants.KEY_PAGEUP -> turner.previous();
            case InputConstants.KEY_HOME -> open(PageRef.INDEX);
            default -> {
                if (minecraft.options.keyInventory.matches(event)) {
                    onClose();
                    return true;
                }
                return super.keyPressed(event);
            }
        }
        return true;
    }

    @Override
    public void removed() {
        if (contents != null) {
            LAST_OPENED.put(bookId, contents.pages().get(turner.target()));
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
