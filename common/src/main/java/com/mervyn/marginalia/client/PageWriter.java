package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Widget;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class PageWriter {

    private final Font font;
    private final Library library;
    private final Consumer<PageRef> open;

    public PageWriter(Font font, Library library, Consumer<PageRef> open) {
        this.font = font;
        this.library = library;
        this.open = open;
    }

    public List<Page> index(Book book) {
        List<Page> pages = new ArrayList<>();
        Page page = new Page();
        pages.add(page);
        page.add(new HeadingBlock(font, TextBlock.styled(book.title())), 0);
        for (String id : book.chapters()) {
            Chapter chapter = library.chapters().get(id);
            if (chapter == null) {
                continue;
            }
            int done = (int) chapter.quests().keySet().stream().filter(quest -> ClientLibrary.progress(Library.questId(id, quest)).complete()).count();
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(chapter.icon())));
            page = place(pages, page, IndexRow.chapter(font, TextBlock.styled(chapter.title()), icon, done, chapter.quests().size(), () -> open.accept(new PageRef(id, ""))), 5);
            for (Map.Entry<String, Quest> entry : chapter.quests().entrySet()) {
                QuestProgress progress = ClientLibrary.progress(Library.questId(id, entry.getKey()));
                PageRef target = chapter.spreads().stream()
                        .filter(spread -> spread.shows(entry.getKey()))
                        .findFirst()
                        .map(spread -> new PageRef(id, spread.id()))
                        .orElse(new PageRef(id, ""));
                page = place(pages, page, IndexRow.quest(font, TextBlock.styled(entry.getValue().title()), progress.complete(), progress.canClaim(entry.getValue()), () -> open.accept(target)), 1);
            }
        }
        if (pages.size() % 2 == 1) {
            pages.add(new Page());
        }
        return pages;
    }

    private static Page place(List<Page> pages, Page page, Block block, int gap) {
        if (page.fits(block, gap)) {
            page.add(block, gap);
            return page;
        }
        Page fresh = new Page();
        fresh.add(block, 0);
        pages.add(fresh);
        return fresh;
    }

    public List<Page> spread(PageRef ref) {
        Chapter chapter = library.chapters().get(ref.chapter());
        Spread spread = chapter.spreads().stream().filter(candidate -> candidate.id().equals(ref.spread())).findFirst().orElseThrow();
        return List.of(page(ref, chapter, spread.left(), "left"), page(ref, chapter, spread.right(), "right"));
    }

    private Page page(PageRef ref, Chapter chapter, List<Widget> widgets, String side) {
        Page page = new Page();
        for (Widget widget : widgets) {
            Block block = switch (widget) {
                case Widget.Heading heading -> new HeadingBlock(font, TextBlock.styled(heading.text()));
                case Widget.Text text -> new TextBlock(font, TextBlock.styled(text.text()), Page.TEXT_WIDTH, Ink.DARK, false,
                        target -> open.accept(PageRef.parse(target, ref.chapter())));
                case Widget.Image image -> new ImageBlock(font, image);
                case Widget.QuestEntry entry -> chapter.quests().containsKey(entry.quest())
                        ? new QuestBlock(font, Library.questId(ref.chapter(), entry.quest()), chapter.quests().get(entry.quest()))
                        : null;
            };
            if (block != null) {
                page.add(block, 8);
            }
        }
        if (page.isOverfull()) {
            Constants.LOG.warn("The {} page of {}#{} has more on it than fits", side, ref.chapter(), ref.spread());
        }
        return page;
    }
}
