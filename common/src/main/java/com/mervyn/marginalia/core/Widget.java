package com.mervyn.marginalia.core;

import java.util.Optional;

public sealed interface Widget {

    record Heading(Line text) implements Widget {
    }

    record Text(Line text) implements Widget {
    }

    record Image(String texture, int width, int height, Optional<Line> caption) implements Widget {
    }

    record QuestEntry(String quest) implements Widget {
    }
}
