package com.mervyn.marginalia.core;

public sealed interface Edit {

    record Stick(int id, String colour, PageRef page, boolean right, Spot spot) implements Edit {
    }

    record Write(int id, String colour, String text) implements Edit {
    }

    record Move(int id, PageRef page, boolean right, Spot spot) implements Edit {
    }

    record Peel(int id) implements Edit {
    }

    record Slide(String printed, Spot spot) implements Edit {
    }

    record Mark(String ribbon, PageRef page) implements Edit {
    }

    record Unmark(String ribbon) implements Edit {
    }
}
