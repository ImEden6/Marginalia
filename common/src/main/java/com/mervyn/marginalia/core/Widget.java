package com.mervyn.marginalia.core;

import java.util.Optional;

public sealed interface Widget {

    record Heading(Line text) implements Widget {
    }

    record Text(Line text) implements Widget {
    }

    record Image(String texture, Optional<String> coloured, Optional<String> quest, boolean taped, int width, int height, Optional<Line> caption, Optional<Spot> at) implements Widget {
    }

    enum Subject {
        ITEM, ENTITY
    }

    record Sketch(Subject subject, String id, int turn, Optional<String> quest, boolean taped, int width, int height, Optional<Line> caption, Optional<Spot> at) implements Widget {
    }

    record Note(String id, String colour, Optional<Line> text, Optional<Picture> picture, int width, Spot at) implements Widget {
    }

    record Picture(String texture, int width, int height) {
    }

    record QuestEntry(String quest) implements Widget {
    }
}
