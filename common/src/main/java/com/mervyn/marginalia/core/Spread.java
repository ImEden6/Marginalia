package com.mervyn.marginalia.core;

import java.util.List;
import java.util.stream.Stream;

public record Spread(String id, List<Widget> left, List<Widget> right) {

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
