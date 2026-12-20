package com.mervyn.marginalia.core;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public record Spread(String id, Optional<String> quest, List<Widget> left, List<Widget> right) {

    public Spread(String id, List<Widget> left, List<Widget> right) {
        this(id, Optional.empty(), left, right);
    }

    public Stream<String> quests() {
        return Stream.concat(quest.stream(), widgets().filter(Widget.QuestEntry.class::isInstance).map(widget -> ((Widget.QuestEntry) widget).quest()));
    }

    public Stream<Widget> widgets() {
        return Stream.concat(left.stream(), right.stream());
    }

    public Stream<Widget.Note> notes() {
        return widgets().filter(Widget.Note.class::isInstance).map(Widget.Note.class::cast);
    }

    public boolean shows(String quest) {
        return widgets().anyMatch(widget -> widget instanceof Widget.QuestEntry entry && entry.quest().equals(quest));
    }
}
