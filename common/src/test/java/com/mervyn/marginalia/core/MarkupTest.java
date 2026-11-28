package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MarkupTest {

    private static Markup.Run plain(String text) {
        return new Markup.Run(text, false, false, "");
    }

    @Test
    void readsBoldItalicAndLinks() {
        assertEquals(List.of(
                plain("Start with "),
                new Markup.Run("wood", true, false, ""),
                plain(", "),
                new Markup.Run("any", false, true, ""),
                plain(" tree. "),
                new Markup.Run("Back", false, false, "index")
        ), Markup.parse("Start with **wood**, *any* tree. [Back](index)"));
    }

    @Test
    void leavesLoneMarkersAlone() {
        assertEquals(List.of(plain("2 * 3 [maybe] **")), Markup.parse("2 * 3 [maybe] **"));
        assertEquals(List.of(plain("*not italic*")), Markup.parse("\\*not italic\\*"));
    }

    @Test
    void skipsBracketsBeforeALink() {
        assertEquals(List.of(plain("[a] "), new Markup.Run("b", false, false, "#c")), Markup.parse("[a] [b](#c)"));
    }
}
