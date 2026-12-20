package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Widget;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public class PageWriter {

    private static final int ROW_BELOW = 22;

    private final Font font;
    private final Library library;
    private final Moments moments;
    private final Consumer<PageRef> open;

    public PageWriter(Font font, Library library, Moments moments, Consumer<PageRef> open) {
        this.font = font;
        this.library = library;
        this.moments = moments;
        this.open = open;
    }

    public List<Page> index(Book book, IndexFilter filter, Runnable filtered) {
        List<Page> pages = index(book, new IndexFilter(), filter, filtered);
        if (filter.isEmpty()) {
            return pages;
        }
        List<Page> found = index(book, filter, filter, filtered);
        while (found.size() < pages.size()) {
            found.add(new Page());
        }
        return found;
    }

    private List<Page> index(Book book, IndexFilter filter, IndexFilter shown, Runnable filtered) {
        List<Page> pages = new ArrayList<>();
        Page page = new Page();
        pages.add(page);
        page.add(new HeadingBlock(font, TextBlock.styled(book.title())), 0);
        page.addAtBottom(new FilterBlock(shown, filtered));
        boolean empty = true;
        for (String id : book.chapters()) {
            Chapter chapter = library.chapters().get(id);
            if (chapter == null || !chapter.spreads().isEmpty() && chapter.spreads().stream().allMatch(spread -> library.isHidden(id, spread, ClientLibrary::progress))) {
                continue;
            }
            List<String> quests = chapter.quests().keySet().stream().filter(quest -> filter.shows(library, Library.questId(id, quest), chapter.quests().get(quest))).toList();
            if (quests.isEmpty() && !filter.isEmpty()) {
                continue;
            }
            empty = false;
            Library.Tally tally = library.tally(id, ClientLibrary::progress);
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(chapter.icon())));
            page = place(pages, page, IndexRow.chapter(font, TextBlock.styled(chapter.title()), icon, tally.done(), tally.total(), () -> open.accept(new PageRef(id, ""))), 5, quests.isEmpty() ? 0 : ROW_BELOW);
            for (String name : quests) {
                Quest entry = chapter.quests().get(name);
                String quest = Library.questId(id, name);
                QuestProgress progress = ClientLibrary.progress(quest);
                boolean locked = !library.unlocked(quest, ClientLibrary::progress);
                page = place(pages, page, IndexRow.quest(font, moments, quest, TextBlock.styled(entry.title()), entry.rules().optional(), progress.complete(), locked, progress.canClaim(entry), () -> open.accept(library.pageOf(quest))), 1, 0);
            }
        }
        if (empty) {
            page.add(new TextBlock(font, Component.translatable("marginalia.nothing_found"), Page.TEXT_WIDTH, Ink.ink().faint(), true, link -> {
            }), 12);
        }
        if (pages.size() % 2 == 1) {
            pages.add(new Page());
        }
        return pages;
    }

    private static Page place(List<Page> pages, Page page, Block block, int gap, int below) {
        if (page.fits(block, gap + below)) {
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
        return List.of(page(ref, chapter, spread, spread.left()), page(ref, chapter, spread, spread.right()));
    }

    private void openQuest(String quest) {
        if (library.quest(quest) != null) {
            open.accept(library.pageOf(quest));
        }
    }

    private static String follows(Optional<String> quest, Spread spread) {
        return quest.or(() -> spread.widgets()
                .filter(Widget.QuestEntry.class::isInstance)
                .map(widget -> ((Widget.QuestEntry) widget).quest())
                .findFirst()).orElse("");
    }

    private ImageBlock image(PageRef ref, Chapter chapter, Spread spread, Widget.Image image) {
        String quest = follows(image.quest(), spread);
        return new ImageBlock(font, image, moments, Library.questId(ref.chapter(), quest), chapter.quests().get(quest));
    }

    private SketchBlock sketch(PageRef ref, Chapter chapter, Spread spread, Widget.Sketch sketch) {
        String quest = follows(sketch.quest(), spread);
        return new SketchBlock(font, sketch, moments, Library.questId(ref.chapter(), quest), chapter.quests().get(quest));
    }

    private Page page(PageRef ref, Chapter chapter, Spread spread, List<Widget> widgets) {
        Page page = new Page();
        for (int i = 0; i < widgets.size(); i++) {
            Widget widget = widgets.get(i);
            Block block = switch (widget) {
                case Widget.Heading heading -> new HeadingBlock(font, TextBlock.styled(heading.text()));
                case Widget.Text text -> new TextBlock(font, TextBlock.styled(text.text()), Page.TEXT_WIDTH, Ink.ink().text(), false,
                        target -> open.accept(PageRef.parse(target, ref.chapter())));
                case Widget.Image image -> image(ref, chapter, spread, image);
                case Widget.Sketch sketch -> sketch(ref, chapter, spread, sketch);
                case Widget.QuestEntry entry -> chapter.quests().containsKey(entry.quest()) && !library.isHidden(Library.questId(ref.chapter(), entry.quest()), ClientLibrary::progress)
                        ? new QuestBlock(font, Library.questId(ref.chapter(), entry.quest()), library, moments, this::openQuest)
                        : null;
                case Widget.Note note -> null;
            };
            Optional<Spot> at = switch (widget) {
                case Widget.Image image -> image.at();
                case Widget.Sketch sketch -> sketch.at();
                default -> Optional.empty();
            };
            if (at.isPresent()) {
                page.put(block, at.get(), i);
            } else if (block != null) {
                page.add(block, 6, i);
            }
        }
        return page;
    }
}
