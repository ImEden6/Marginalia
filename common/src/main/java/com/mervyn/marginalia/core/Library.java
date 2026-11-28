package com.mervyn.marginalia.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record Library(Map<String, Book> books, Map<String, Chapter> chapters) {

    public static final Library EMPTY = new Library(Map.of(), Map.of());

    public static String questId(String chapter, String quest) {
        return chapter + "#" + quest;
    }

    public Quest quest(String id) {
        int hash = id.indexOf('#');
        Chapter chapter = hash < 0 ? null : chapters.get(id.substring(0, hash));
        return chapter == null ? null : chapter.quests().get(id.substring(hash + 1));
    }

    public List<String> problems() {
        List<String> problems = new ArrayList<>();
        books.forEach((id, book) -> book.chapters().stream()
                .filter(chapter -> !chapters.containsKey(chapter))
                .forEach(chapter -> problems.add("book " + id + " lists chapter " + chapter + ", which is missing or broken")));
        chapters.forEach((id, chapter) -> {
            Set<String> seen = new HashSet<>();
            for (Spread spread : chapter.spreads()) {
                String where = "chapter " + id + ", spread " + spread.id();
                if (!seen.add(spread.id())) {
                    problems.add(where + ": this id is used twice");
                }
                spread.widgets().forEach(widget -> check(widget, id, where, problems));
            }
        });
        return problems;
    }

    private void check(Widget widget, String chapter, String where, List<String> problems) {
        switch (widget) {
            case Widget.QuestEntry entry when !chapters.get(chapter).quests().containsKey(entry.quest()) ->
                    problems.add(where + ": there is no quest named " + entry.quest());
            case Widget.Text(Line line) when !line.translate() -> Markup.parse(line.text()).stream()
                    .filter(run -> !run.link().isEmpty() && !exists(PageRef.parse(run.link(), chapter)))
                    .forEach(run -> problems.add(where + ": the link to " + run.link() + " goes nowhere"));
            default -> {
            }
        }
    }

    private boolean exists(PageRef ref) {
        if (ref.equals(PageRef.INDEX)) {
            return true;
        }
        Chapter chapter = chapters.get(ref.chapter());
        return chapter != null && (ref.spread().isEmpty() || chapter.spreads().stream().anyMatch(spread -> spread.id().equals(ref.spread())));
    }
}
