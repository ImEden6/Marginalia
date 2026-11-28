package com.mervyn.marginalia.core;

import java.util.ArrayList;
import java.util.List;

public record Contents(List<PageRef> pages) {

    public static Contents of(Library library, Book book, int indexSpreads) {
        List<PageRef> pages = new ArrayList<>();
        for (int i = 0; i < indexSpreads; i++) {
            pages.add(new PageRef("", String.valueOf(i)));
        }
        for (String id : book.chapters()) {
            Chapter chapter = library.chapters().get(id);
            if (chapter != null) {
                chapter.spreads().forEach(spread -> pages.add(new PageRef(id, spread.id())));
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
}
