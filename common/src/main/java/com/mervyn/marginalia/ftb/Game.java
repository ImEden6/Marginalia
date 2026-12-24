package com.mervyn.marginalia.ftb;

import com.mervyn.marginalia.core.Line;

import java.util.List;

public interface Game {

    enum Kind {
        ITEM, ENTITY, STATISTIC, BLOCK, FLUID, BIOME, STRUCTURE, DIMENSION, ADVANCEMENT
    }

    boolean has(Kind kind, String id);

    Line name(Kind kind, String id);

    List<String> shownNames(String item);

    String translate(String key);

    default String plain(Line line) {
        String text = line.translate() ? translate(line.text()) : line.text();
        return text == null ? line.text() : text;
    }

    static String readable(String id) {
        String words = id.substring(Math.max(id.lastIndexOf('/'), id.lastIndexOf(':')) + 1).replace('_', ' ').strip();
        return words.isEmpty() ? id : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }
}
