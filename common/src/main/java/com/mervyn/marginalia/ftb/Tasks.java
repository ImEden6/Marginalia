package com.mervyn.marginalia.ftb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Spot;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.mervyn.marginalia.ftb.LooseJson.*;

class Tasks {

    private static final Line TICK = new Line("marginalia.import.tick", true);
    private static final String KILL = "Kill ";
    private static final int TEXT_LEFT = 14;
    private static final int PICTURE_WIDTH = 18;
    private static final int PICTURE_HEIGHT = 16;
    private static final int GAP = 4;
    private static final int LINE_HEIGHT = 10;

    private final FtbFolder folder;
    private final Game game;
    private final Words words;
    private final Report report;
    private final Map<String, JsonObject> files;
    private final String book;

    record Made(String name, JsonObject objective, int height) {
    }

    Tasks(FtbFolder folder, Game game, Words words, Report report, Map<String, JsonObject> files, String book) {
        this.folder = folder;
        this.game = game;
        this.words = words;
        this.report = report;
        this.files = files;
        this.book = book;
    }

    Line title(JsonObject task) {
        String own = folder.title("task", task);
        return own.isBlank() ? subject(task) : words.line(own, own);
    }

    private Line subject(JsonObject task) {
        String type = string(task, "type");
        return switch (type) {
            case "item" -> {
                ItemMatch match = ItemMatch.read(task.get("item"));
                yield match.items().stream().findFirst().map(this::itemName).orElse(new Line(Game.readable(match.id()), false));
            }
            case "kill" -> string(task, "entity").isEmpty() ? new Line(Game.readable(type), false) : game.name(Game.Kind.ENTITY, string(task, "entity"));
            case "dimension" -> game.name(Game.Kind.DIMENSION, string(task, "dimension"));
            case "biome" -> game.name(Game.Kind.BIOME, string(task, "biome"));
            case "structure" -> game.name(Game.Kind.STRUCTURE, string(task, "structure"));
            case "advancement" -> game.name(Game.Kind.ADVANCEMENT, string(task, "advancement"));
            case "stat" -> game.name(Game.Kind.STATISTIC, string(task, "stat"));
            case "observation" -> new Line(Game.readable(string(task, "to_observe").replaceFirst("\\[.*", "")), false);
            case "checkmark" -> TICK;
            default -> new Line((Game.readable(type) + " " + string(task, "value")).strip(), false);
        };
    }

    private Line itemName(String item) {
        return item.startsWith("#") ? new Line(Game.readable(item.substring(1)), false) : game.name(Game.Kind.ITEM, item);
    }

    Optional<String> item(JsonObject task) {
        return string(task, "type").equals("item")
                ? ItemMatch.read(task.get("item")).items().stream().filter(item -> !item.startsWith("#") && game.has(Game.Kind.ITEM, item)).findFirst()
                : Optional.empty();
    }

    Optional<String> known(String item) {
        if (game.has(Game.Kind.ITEM, item)) {
            return Optional.of(item);
        }
        String renamed = item.replaceFirst("^#forge:", "#c:");
        return !renamed.equals(item) && game.has(Game.Kind.ITEM, renamed) ? Optional.of(renamed) : Optional.empty();
    }

    Made convert(JsonObject task, String quest, Line questTitle, String where) {
        String own = folder.title("task", task);
        Optional<Line> title = own.isBlank() ? Optional.empty() : Optional.of(words.line(own, where));
        JsonObject objective = switch (string(task, "type")) {
            case "item" -> item(task, quest, where);
            case "kill" -> counted(task, "minecraft:killed", Game.Kind.ENTITY, string(task, "entity"), false, where);
            case "stat" -> counted(task, "minecraft:custom", Game.Kind.STATISTIC, string(task, "stat"), true, where);
            case "dimension" -> place(Game.Kind.DIMENSION, "dimension", string(task, "dimension"), where);
            case "biome" -> place(Game.Kind.BIOME, "biomes", string(task, "biome"), where);
            case "structure" -> place(Game.Kind.STRUCTURE, "structures", string(task, "structure"), where);
            case "advancement" -> advancement(string(task, "advancement"), where);
            case "location" -> location(task);
            case "checkmark" -> typed("checkmark");
            default -> {
                report.add(Loss.TASK, where, string(task, "type"));
                yield typed("checkmark");
            }
        };
        String type = string(objective, "type");
        boolean stat = type.equals("marginalia:stat");
        boolean checkmark = type.equals("marginalia:checkmark");
        boolean needsLabel = checkmark || type.equals("marginalia:location") || type.equals("marginalia:advancement");
        Line name = title.orElseGet(() -> subject(task));
        if (string(task, "type").equals("checkmark") && name.equals(questTitle)) {
            name = TICK;
        }
        if (needsLabel || title.isPresent()) {
            PageFiller.put(objective, "label", name);
        }
        ItemMatch icon = ItemMatch.read(task.get("icon"));
        boolean pictured = type.equals("marginalia:item");
        if (!checkmark && !pictured && game.has(Game.Kind.ITEM, icon.id())) {
            objective.addProperty("icon", icon.id());
            pictured = true;
        }
        int lines = TextSize.lines((stat && title.isEmpty() ? KILL : "") + game.plain(name), false, Spot.TEXT_WIDTH - TEXT_LEFT - (pictured ? PICTURE_WIDTH : 0));
        boolean status = stat || objective.has("count") || objective.has("consume");
        return new Made(Names.plain(game.plain(name)), objective, Math.max(pictured ? PICTURE_HEIGHT : 0, (lines + (status ? 1 : 0)) * LINE_HEIGHT) + GAP);
    }

    private static JsonObject typed(String type) {
        JsonObject objective = new JsonObject();
        objective.addProperty("type", "marginalia:" + type);
        return objective;
    }

    private JsonObject gone(String id, String where) {
        report.add(Loss.NOT_IN_GAME, where, id);
        return typed("checkmark");
    }

    private JsonObject item(JsonObject task, String quest, String where) {
        ItemMatch match = ItemMatch.read(task.get("item"));
        if (!match.understood()) {
            report.add(Loss.FILTER, where);
            return typed("checkmark");
        }
        List<String> items = match.items().stream().flatMap(item -> known(item).stream()).distinct().toList();
        if (items.isEmpty()) {
            return gone(String.join(", ", match.items()), where);
        }
        String matching = string(task, "match_components") + string(task, "match_nbt");
        if (match.hasData() && !matching.isEmpty() && !matching.equals("none") && !matching.equals("false")) {
            report.add(Loss.TASK_DATA, where, match.id());
        }
        JsonObject objective = typed("item");
        objective.addProperty("item", items.size() == 1 ? items.getFirst() : "#" + tag(items, quest));
        count(objective, number(task, "count", 1));
        if (flag(task, "consume_items", flag(folder.data(), "default_consume_items", false))) {
            objective.addProperty("consume", true);
        }
        return objective;
    }

    private String tag(List<String> items, String quest) {
        JsonArray values = new JsonArray();
        items.forEach(values::add);
        JsonObject tag = new JsonObject();
        tag.add("values", values);
        String id = book + "/" + quest;
        for (int i = 2; files.containsKey(FtbImport.file("tags/item", id)); i++) {
            id = book + "/" + quest + "_" + i;
        }
        files.put(FtbImport.file("tags/item", id), tag);
        return id;
    }

    static void count(JsonObject json, double count) {
        if (count > 1) {
            json.addProperty("count", (int) Math.min(Integer.MAX_VALUE, count));
        }
    }

    private JsonObject counted(JsonObject task, String stat, Game.Kind kind, String of, boolean earlier, String where) {
        if (!game.has(kind, of)) {
            return gone(of.isEmpty() ? string(task, "type") : of, where);
        }
        JsonObject objective = typed("stat");
        objective.addProperty("stat", stat);
        objective.addProperty("of", of);
        count(objective, number(task, "value", 1));
        if (earlier) {
            objective.addProperty("count_earlier", true);
        }
        return objective;
    }

    private JsonObject place(Game.Kind kind, String field, String id, String where) {
        if (!game.has(kind, id)) {
            return gone(id, where);
        }
        JsonObject location = new JsonObject();
        location.addProperty(field, id);
        return at(location);
    }

    private static JsonObject at(JsonObject location) {
        JsonObject objective = typed("location");
        objective.add("location", location);
        return objective;
    }

    private JsonObject advancement(String id, String where) {
        if (!game.has(Game.Kind.ADVANCEMENT, id)) {
            return gone(id, where);
        }
        JsonObject objective = typed("advancement");
        objective.addProperty("advancement", id);
        return objective;
    }

    private static JsonObject location(JsonObject task) {
        JsonObject location = new JsonObject();
        if (!flag(task, "ignore_dimension", false)) {
            location.addProperty("dimension", string(task, "dimension"));
        }
        List<String> from = strings(task.get("position"));
        List<String> size = strings(task.get("size"));
        JsonObject position = new JsonObject();
        for (int i = 0; i < Math.min(from.size(), size.size()); i++) {
            JsonObject range = new JsonObject();
            range.add("min", new JsonPrimitive(Double.parseDouble(from.get(i))));
            range.add("max", new JsonPrimitive(Double.parseDouble(from.get(i)) + Double.parseDouble(size.get(i))));
            position.add(List.of("x", "y", "z").get(i), range);
        }
        location.add("position", position);
        return at(location);
    }
}
