package com.mervyn.marginalia.core;

import java.util.ArrayList;
import java.util.List;

public class Markup {

    public record Run(String text, boolean bold, boolean italic, String link) {
    }

    private final String source;
    private final List<Run> runs = new ArrayList<>();
    private final StringBuilder text = new StringBuilder();
    private boolean bold;
    private boolean italic;

    private Markup(String source) {
        this.source = source;
    }

    public static List<Run> parse(String source) {
        Markup markup = new Markup(source);
        markup.read();
        return markup.runs;
    }

    private void read() {
        int i = 0;
        while (i < source.length()) {
            char c = source.charAt(i);
            if (c == '\\' && i + 1 < source.length()) {
                text.append(source.charAt(i + 1));
                i += 2;
            } else if (source.startsWith("**", i)) {
                if (bold || opens("**", i)) {
                    flush("");
                    bold = !bold;
                } else {
                    text.append("**");
                }
                i += 2;
            } else if (c == '*' && (italic || opens("*", i))) {
                flush("");
                italic = !italic;
                i++;
            } else if (c == '[' && link(i) > 0) {
                flush("");
                int middle = source.indexOf("](", i);
                int end = link(i);
                text.append(source, i + 1, middle);
                flush(source.substring(middle + 2, end));
                i = end + 1;
            } else {
                text.append(c);
                i++;
            }
        }
        flush("");
    }

    private boolean opens(String marker, int at) {
        int next = at + marker.length();
        return next < source.length() && !Character.isWhitespace(source.charAt(next)) && source.indexOf(marker, next) >= 0;
    }

    private int link(int at) {
        int middle = source.indexOf("](", at);
        return middle < 0 || source.substring(at + 1, middle).indexOf('[') >= 0 ? -1 : source.indexOf(')', middle);
    }

    private void flush(String link) {
        if (!text.isEmpty()) {
            runs.add(new Run(text.toString(), bold, italic, link));
            text.setLength(0);
        }
    }
}
