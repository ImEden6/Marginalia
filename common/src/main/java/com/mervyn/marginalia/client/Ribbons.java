package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Contents;
import com.mervyn.marginalia.core.Edit;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.PageRef;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.function.IntConsumer;

public class Ribbons {

    private static final Identifier RIBBON = Constants.id("book/ribbon");
    private static final int[] PLACES = {164, 178, 192, 206, 220, 62, 20, 6};
    private static final int WIDTH = 13;
    private static final int HEIGHT = 32;
    private static final int TUCKED = 8;
    private static final int PULLED = 26;

    private final HeldJournal journal;
    private final Contents contents;
    private final Component bookTitle;

    public Ribbons(HeldJournal journal, Contents contents, Component bookTitle) {
        this.journal = journal;
        this.contents = contents;
        this.bookTitle = bookTitle;
    }

    private int spread(String ribbon) {
        PageRef page = journal.annotations().ribbons().get(ribbon);
        return page == null ? -1 : contents.find(page);
    }

    public String at(int mouseX, int mouseY) {
        for (int i = 0; i < PLACES.length; i++) {
            String ribbon = Annotations.RIBBONS.get(i);
            int length = spread(ribbon) < 0 ? TUCKED : PULLED;
            if (mouseX >= PLACES[i] && mouseX < PLACES[i] + WIDTH && mouseY >= Page.HEIGHT && mouseY < Page.HEIGHT + length + 1) {
                return ribbon;
            }
        }
        return null;
    }

    public void draw(PageCanvas canvas, int current, String hovered) {
        for (int i = 0; i < PLACES.length; i++) {
            String ribbon = Annotations.RIBBONS.get(i);
            int spread = spread(ribbon);
            int length = spread < 0 ? TUCKED : PULLED;
            if (ribbon.equals(hovered)) {
                length += spread < 0 ? 4 : 2;
                canvas.handCursor();
                canvas.tooltip(spread < 0 ? Component.translatable("marginalia.ribbon.mark")
                        : spread == current ? Component.translatable("marginalia.ribbon.take")
                        : Component.translatable("marginalia.ribbon.go", title(contents.pages().get(spread))));
            }
            canvas.tinted(RIBBON, PLACES[i], Page.HEIGHT + length - HEIGHT, WIDTH, HEIGHT, Ink.ink().dyed(ribbon));
        }
    }

    private Component title(PageRef page) {
        Library library = ClientLibrary.library();
        return page.chapter().isEmpty() ? bookTitle : TextBlock.styled(library.chapters().get(page.chapter()).title());
    }

    public void click(String ribbon, int current, IntConsumer turnTo) {
        int spread = spread(ribbon);
        if (spread >= 0 && spread != current) {
            turnTo.accept(spread);
            return;
        }
        journal.edit(spread < 0 ? new Edit.Mark(ribbon, contents.pages().get(current)) : new Edit.Unmark(ribbon));
        BookSounds.ribbon();
    }
}
