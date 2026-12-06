package com.mervyn.marginalia.core;

import java.util.List;

public record Note(int id, String writer, String name, String colour, String text, PageRef page, boolean right, Spot spot) {

    public static final int WIDTH = 58;
    public static final int HEIGHT = 42;
    public static final int NARROWEST = 24;
    public static final int WIDEST = 130;
    public static final int SIDE = 6;
    public static final int LONGEST = 120;
    public static final List<String> COLOURS = List.of("yellow", "pink", "green", "blue");

    Note write(String colour, String text) {
        return new Note(id, writer, name, colour, text, page, right, spot);
    }

    Note move(PageRef page, boolean right, Spot spot) {
        return new Note(id, writer, name, colour, text, page, right, spot.on(right, WIDTH, HEIGHT));
    }
}
