package com.mervyn.marginalia.core;

public record PageRef(String chapter, String spread) {

    public static final PageRef INDEX = new PageRef("", "");

    public static PageRef parse(String target, String currentChapter) {
        if (target.equals("index")) {
            return INDEX;
        }
        int hash = target.indexOf('#');
        if (hash < 0) {
            return new PageRef(target, "");
        }
        return new PageRef(hash == 0 ? currentChapter : target.substring(0, hash), target.substring(hash + 1));
    }

    public boolean matches(PageRef page) {
        return chapter.equals(page.chapter) && (spread.isEmpty() || spread.equals(page.spread));
    }
}
