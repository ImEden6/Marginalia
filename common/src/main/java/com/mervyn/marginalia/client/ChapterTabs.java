package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Library;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public class ChapterTabs {

    public static final int WIDTH = 18;
    public static final int HEIGHT = 17;
    private static final Identifier TAB = Constants.id("book/tab_chapter");
    private static final Identifier TAB_HOVERED = Constants.id("book/tab_chapter_hovered");
    private static final Identifier TAB_CURRENT = Constants.id("book/tab_chapter_current");
    private static final int SPACING = 21;
    private static final int FLAG_ROOM = 27;
    private static final int ROOM = StickyNotes.LAST_FLAG - FLAG_ROOM - StickyNotes.FLAGS_BELOW - BookScreen.CHAPTER_TABS_Y;
    private static final float ICON_SCALE = 0.75F;
    private static final List<String> USUAL_ORDER = List.of("green", "orange", "blue", "red", "purple", "cyan", "yellow", "brown");

    private record Tab(String chapter, Component title, ItemStack icon, int colour) {
    }

    private final List<Tab> tabs = new ArrayList<>();

    public ChapterTabs(Library library, Book book) {
        this(library, book, chapter -> !library.chapters().get(chapter).spreads().isEmpty());
    }

    public ChapterTabs(Library library, Book book, Predicate<String> shows) {
        for (String id : book.chapters()) {
            Chapter chapter = library.chapters().get(id);
            if (chapter != null && shows.test(id)) {
                String colour = chapter.tabColour().isEmpty() ? USUAL_ORDER.get(tabs.size() % USUAL_ORDER.size()) : chapter.tabColour();
                tabs.add(new Tab(id, TextBlock.styled(chapter.title()), new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(chapter.icon()))), Ink.ink().dyed(colour)));
            }
        }
    }

    private int y(int index) {
        return tabs.size() * SPACING <= ROOM ? index * SPACING : index * (ROOM - HEIGHT) / (tabs.size() - 1);
    }

    public int bottom() {
        return tabs.isEmpty() ? 0 : y(tabs.size() - 1) + HEIGHT;
    }

    private Tab tab(String chapter) {
        return tabs.stream().filter(tab -> tab.chapter.equals(chapter)).findFirst().orElse(null);
    }

    public Component title(String chapter) {
        Tab tab = tab(chapter);
        return tab == null ? Component.literal(chapter) : tab.title;
    }

    public ItemStack icon(String chapter) {
        Tab tab = tab(chapter);
        return tab == null ? ItemStack.EMPTY : tab.icon;
    }

    private int indexAt(int mouseX, int mouseY) {
        for (int i = tabs.size() - 1; i >= 0; i--) {
            if (mouseX >= 0 && mouseX < WIDTH && mouseY >= y(i) && mouseY < y(i) + HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    public String at(int mouseX, int mouseY) {
        int index = indexAt(mouseX, mouseY);
        return index < 0 ? null : tabs.get(index).chapter;
    }

    public void draw(PageCanvas canvas, int mouseX, int mouseY, String current, boolean overPages) {
        int hovered = indexAt(mouseX, mouseY);
        for (int i = 0; i < tabs.size(); i++) {
            Tab tab = tabs.get(i);
            boolean open = tab.chapter.equals(current);
            if (open != overPages) {
                continue;
            }
            canvas.tinted(open ? TAB_CURRENT : i == hovered ? TAB_HOVERED : TAB, 0, y(i), WIDTH, HEIGHT, tab.colour);
            canvas.push();
            canvas.move(open || i == hovered ? 4 : 3, y(i) + 2);
            canvas.stretch(ICON_SCALE, ICON_SCALE);
            canvas.item(tab.icon, 0, 0);
            canvas.pop();
        }
        if (hovered >= 0) {
            canvas.tooltip(tabs.get(hovered).title);
            canvas.handCursor();
        }
    }
}
