package com.mervyn.marginalia.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

public record Contents(List<PageRef> pages) {

    public static Contents of(Library library, Book book, int indexSpreads, Function<String, QuestProgress> progress) {
        List<PageRef> pages = new ArrayList<>();
        for (int i = 0; i < indexSpreads; i++) {
            pages.add(new PageRef("", String.valueOf(i)));
        }
        for (String id : book.chapters()) {
            Chapter chapter = library.chapters().get(id);
            if (chapter != null) {
                chapter.spreads().stream().filter(spread -> !library.isHidden(id, spread, progress)).forEach(spread -> pages.add(new PageRef(id, spread.id())));
            }
        }
        return new Contents(List.copyOf(pages));
    }

    public int size() {
        return pages.size();
    }

    public int find(PageRef ref) {
        for (int i = 0; i < pages.size(); i++) {
            if (ref.matches(pages.get(i))) {
                return i;
            }
        }
        return -1;
    }

    public int nearest(Contents before, int spread) {
        return IntStream.rangeClosed(0, spread).map(back -> find(before.pages.get(spread - back))).filter(at -> at >= 0).findFirst().orElse(0);
    }
}
