package com.mervyn.marginalia.ftb;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class Names {

    private static final int LONGEST = 40;

    private final Set<String> taken = new HashSet<>();

    public static String plain(String text) {
        String name = text.toLowerCase(Locale.ROOT).replace("'", "").replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        return name.length() <= LONGEST ? name : name.substring(0, LONGEST).replaceAll("_[^_]*$", "");
    }

    public String take(String wanted) {
        String name = wanted;
        for (int i = 2; !taken.add(name); i++) {
            name = wanted + "_" + i;
        }
        return name;
    }

    public String take(String text, String otherwise) {
        String name = plain(text);
        return take(name.isEmpty() ? otherwise.toLowerCase(Locale.ROOT) : name);
    }
}
