package com.mervyn.marginalia.ftb;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Markup;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Words {

    public sealed interface Piece {

        record Text(List<Markup.Run> runs) implements Piece {
        }

        record Key(String key) implements Piece {
        }

        record Picture(String texture, int width, int height) implements Piece {
        }

        record Break() implements Piece {
        }
    }

    private static final Pattern PICTURE = Pattern.compile("\\{image:([^ }]+)([^}]*)}");
    private static final Pattern KEY = Pattern.compile("\\{([\\w.\\-]+)}");
    private static final Pattern CODE = Pattern.compile("(?<!\\\\)[&§](?:#[0-9a-fA-F]{6}|[0-9a-fk-orzA-FK-ORZ])");
    private static final String PAGE_BREAK = "{@pagebreak}";
    private static final int PICTURE_SIZE = 100;
    private static final int WIDEST_PICTURE = 100;
    private static final int TALLEST_PICTURE = 120;

    private final Game game;
    private final Report report;

    public Words(Game game, Report report) {
        this.game = game;
        this.report = report;
    }

    public Line line(String text, String where) {
        List<Piece> pieces = pieces(List.of(text), where);
        if (pieces.size() == 1 && pieces.getFirst() instanceof Piece.Key(String key)) {
            return new Line(key, true);
        }
        StringBuilder plain = new StringBuilder();
        pieces.forEach(piece -> {
            if (piece instanceof Piece.Text(List<Markup.Run> runs)) {
                runs.forEach(run -> plain.append(run.text()));
            }
        });
        String name = plain.toString().replaceAll("\\s+", " ").strip();
        return new Line(Markup.write(List.of(new Markup.Run(name, false, false, ""))), false);
    }

    public List<Piece> pieces(List<String> lines, String where) {
        List<Piece> pieces = new ArrayList<>();
        List<Markup.Run> paragraph = new ArrayList<>();
        for (String raw : lines) {
            String line = unwrapped(raw, where);
            Matcher picture = PICTURE.matcher(line);
            if (line.strip().equals(PAGE_BREAK)) {
                close(paragraph, pieces);
                pieces.add(new Piece.Break());
                continue;
            }
            if (picture.find()) {
                close(paragraph, pieces);
                picture(picture.group(1), picture.group(2), where, pieces);
                line = picture.replaceAll("");
            }
            Matcher whole = KEY.matcher(line.strip());
            if (whole.matches() && game.translate(whole.group(1)) == null) {
                close(paragraph, pieces);
                report.add(Loss.TEXT_KEY, where, whole.group(1));
                pieces.add(new Piece.Key(whole.group(1)));
                continue;
            }
            for (String part : unwrapped(translated(line, where), where).replace("\\n", "\n").split("\n", -1)) {
                if (part.isBlank() || CODE.matcher(part).replaceAll("").isBlank()) {
                    close(paragraph, pieces);
                    continue;
                }
                if (!paragraph.isEmpty()) {
                    append(paragraph, "\n", false, false);
                }
                style(part, paragraph);
            }
        }
        close(paragraph, pieces);
        return pieces;
    }

    private static void close(List<Markup.Run> paragraph, List<Piece> pieces) {
        if (!paragraph.isEmpty()) {
            pieces.add(new Piece.Text(List.copyOf(paragraph)));
            paragraph.clear();
        }
    }

    private String translated(String line, String where) {
        return KEY.matcher(line).replaceAll(match -> {
            String found = game.translate(match.group(1));
            if (found == null) {
                report.add(Loss.TEXT_KEY, where, match.group(1));
            }
            return Matcher.quoteReplacement(found == null ? match.group() : found);
        });
    }

    private String unwrapped(String line, String where) {
        String text = line.strip();
        if (!(text.startsWith("[") && text.endsWith("]") || text.startsWith("{") && text.endsWith("}"))) {
            return line;
        }
        try {
            JsonElement json = JsonParser.parseString(text);
            if (json instanceof JsonObject object && !object.has("text") && !object.has("translate")
                    || json instanceof JsonArray array && array.asList().stream().allMatch(element -> element.isJsonPrimitive() || element.isJsonArray())) {
                return line;
            }
            if (text.contains("clickEvent") || text.contains("click_event")) {
                report.add(Loss.CLICKABLE, where);
            }
            return spoken(json);
        } catch (JsonParseException e) {
            return line;
        }
    }

    private String spoken(JsonElement json) {
        StringBuilder text = new StringBuilder();
        switch (json) {
            case JsonArray array -> array.forEach(part -> text.append(spoken(part)));
            case JsonObject object -> {
                String key = LooseJson.string(object, "translate");
                text.append(key.isEmpty() ? LooseJson.string(object, "text") : game.plain(new Line(key, true)));
                if (object.has("extra")) {
                    text.append(spoken(object.get("extra")));
                }
            }
            default -> text.append(json.getAsString());
        }
        return text.toString();
    }

    private void picture(String texture, String settings, String where, List<Piece> pieces) {
        if (!texture.endsWith(".png")) {
            report.add(Loss.PICTURE, where, texture);
            return;
        }
        double width = setting(settings, "width");
        double height = setting(settings, "height");
        double fit = Math.min(1, Math.min(WIDEST_PICTURE / width, TALLEST_PICTURE / height));
        pieces.add(new Piece.Picture(texture, (int) Math.max(1, Math.round(width * fit)), (int) Math.max(1, Math.round(height * fit))));
    }

    private static double setting(String settings, String name) {
        Matcher value = Pattern.compile("\\b" + name + ":(\\d+)").matcher(settings);
        return value.find() ? Math.max(1, Double.parseDouble(value.group(1))) : PICTURE_SIZE;
    }

    private static void style(String text, List<Markup.Run> runs) {
        boolean bold = false;
        boolean italic = false;
        Matcher code = CODE.matcher(text);
        int from = 0;
        while (code.find()) {
            append(runs, unescaped(text.substring(from, code.start())), bold, italic);
            from = code.end();
            switch (Character.toLowerCase(text.charAt(code.end() - 1))) {
                case 'l' -> bold = true;
                case 'o' -> italic = true;
                case 'r' -> {
                    bold = false;
                    italic = false;
                }
                default -> {
                }
            }
        }
        append(runs, unescaped(text.substring(from)), bold, italic);
    }

    private static String unescaped(String text) {
        return text.replaceAll("\\\\([&\"\\\\])", "$1");
    }

    static void append(List<Markup.Run> runs, String text, boolean bold, boolean italic) {
        if (text.isEmpty()) {
            return;
        }
        Markup.Run last = runs.isEmpty() ? null : runs.getLast();
        if (last != null && (last.bold() == bold && last.italic() == italic || text.isBlank())) {
            runs.set(runs.size() - 1, new Markup.Run(last.text() + text, last.bold(), last.italic(), ""));
        } else {
            runs.add(new Markup.Run(text, bold, italic, ""));
        }
    }
}
