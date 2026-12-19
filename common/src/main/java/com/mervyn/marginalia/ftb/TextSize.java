package com.mervyn.marginalia.ftb;

import com.mervyn.marginalia.core.Markup;

import java.util.ArrayList;
import java.util.List;

// Guesses how the book will wrap text, because a dedicated server has no font to measure with.
public class TextSize {

    private static final int USUAL_WIDTH = 6;
    private static final int WIDE_WIDTH = 9;
    private static final int FIRST_WIDE = 0x2E80;

    public static int width(char c) {
        return switch (c) {
            case '!', '\'', ',', '.', ':', ';', 'i', '|' -> 2;
            case '`', 'l' -> 3;
            case ' ', '"', '(', ')', '*', 'I', '[', ']', 't', '{', '}' -> 4;
            case '<', '>', 'f', 'k' -> 5;
            case '@', '~' -> 7;
            default -> isWide(c) ? WIDE_WIDTH : USUAL_WIDTH;
        };
    }

    private static boolean isWide(char c) {
        return c >= FIRST_WIDE;
    }

    private static int width(Markup.Run word) {
        return word.text().chars().map(c -> width((char) c) + (word.bold() ? 1 : 0)).sum();
    }

    public static int lines(String text, boolean bold, int width) {
        return lines(List.of(new Markup.Run(text, bold, false, "")), width).size();
    }

    public static List<List<Markup.Run>> lines(List<Markup.Run> runs, int width) {
        List<List<Markup.Run>> lines = new ArrayList<>();
        List<Markup.Run> line = new ArrayList<>();
        int used = 0;
        for (List<Markup.Run> word : words(runs)) {
            Markup.Run last = word.getLast();
            int size = word.stream().mapToInt(TextSize::width).sum();
            int spaces = last.text().length() - last.text().stripTrailing().length();
            if (used > 0 && used + size - spaces * width(' ') > width) {
                lines.add(line);
                line = new ArrayList<>();
                used = 0;
            }
            for (Markup.Run part : word) {
                for (char c : part.text().toCharArray()) {
                    int next = width(new Markup.Run(String.valueOf(c), part.bold(), part.italic(), ""));
                    if (used > 0 && used + next > width && c != ' ' && c != '\n') {
                        lines.add(line);
                        line = new ArrayList<>();
                        used = 0;
                    }
                    used += next;
                    Words.append(line, String.valueOf(c), part.bold(), part.italic());
                }
            }
            if (last.text().endsWith("\n")) {
                lines.add(line);
                line = new ArrayList<>();
                used = 0;
            }
        }
        if (!line.isEmpty()) {
            lines.add(line);
        }
        return lines;
    }

    private static List<List<Markup.Run>> words(List<Markup.Run> runs) {
        List<List<Markup.Run>> words = new ArrayList<>();
        List<Markup.Run> word = new ArrayList<>();
        for (Markup.Run run : runs) {
            int from = 0;
            for (int i = 0; i < run.text().length(); i++) {
                char c = run.text().charAt(i);
                if (c == ' ' || c == '\n' || isWide(c)) {
                    word.add(new Markup.Run(run.text().substring(from, i + 1), run.bold(), run.italic(), ""));
                    words.add(word);
                    word = new ArrayList<>();
                    from = i + 1;
                }
            }
            if (from < run.text().length()) {
                word.add(new Markup.Run(run.text().substring(from), run.bold(), run.italic(), ""));
            }
        }
        if (!word.isEmpty()) {
            words.add(word);
        }
        return words;
    }
}
