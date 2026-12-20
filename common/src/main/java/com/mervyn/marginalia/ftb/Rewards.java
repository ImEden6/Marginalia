package com.mervyn.marginalia.ftb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mervyn.marginalia.core.Line;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.mervyn.marginalia.ftb.LooseJson.*;

class Rewards {

    private static final Line SURPRISE = new Line("marginalia.reward.surprise", true);
    private static final int WEIGHT_STEPS = 100;

    private final FtbFolder folder;
    private final Game game;
    private final Tasks tasks;
    private final Words words;
    private final Report report;
    private final Map<String, JsonObject> files;
    private final String book;
    private final Names tableNames = new Names();
    private final Map<String, String> tableIds = new HashMap<>();

    record Made(String name, JsonObject reward) {
    }

    Rewards(FtbFolder folder, Game game, Tasks tasks, Words words, Report report, Map<String, JsonObject> files, String book) {
        this.folder = folder;
        this.game = game;
        this.tasks = tasks;
        this.words = words;
        this.report = report;
        this.files = files;
        this.book = book;
    }

    Optional<Made> convert(JsonObject reward, String where) {
        String type = type(reward);
        Optional<JsonObject> made = switch (type) {
            case "item" -> item(reward, where);
            case "xp" -> experience("points", number(reward, "xp", 0));
            case "xp_levels" -> experience("levels", number(reward, "xp_levels", 5));
            case "command" -> Optional.of(command(reward, where));
            case "choice" -> choice(reward, where);
            case "gamestage" -> Optional.of(command((flag(reward, "remove", false) ? "tag @s remove " : "tag @s add ") + Tasks.tagName(string(reward, "stage")), reward, SURPRISE, where));
            case "advancement" -> advancement(reward, where);
            case "random", "loot" -> loot(reward, type.equals("loot"), where);
            default -> {
                report.add(Loss.REWARD, where, type);
                yield Optional.empty();
            }
        };
        return made.map(json -> new Made(json.has("item") ? Names.plain(Game.readable(string(json, "item"))) : type, json));
    }

    private static String type(JsonObject reward) {
        return reward.has("type") ? string(reward, "type") : "item";
    }

    private static JsonObject typed(String type) {
        JsonObject reward = new JsonObject();
        reward.addProperty("type", "marginalia:" + type);
        return reward;
    }

    private Optional<String> itemId(JsonObject reward, String where) {
        ItemMatch match = ItemMatch.read(reward.get("item"));
        if (!game.has(Game.Kind.ITEM, match.id())) {
            report.add(Loss.REWARD, where, match.id());
            return Optional.empty();
        }
        if (match.hasData()) {
            report.add(Loss.REWARD_DATA, where, match.id());
        }
        return Optional.of(match.id());
    }

    private Optional<JsonObject> item(JsonObject reward, String where) {
        return itemId(reward, where).map(id -> {
            JsonObject made = typed("item");
            made.addProperty("item", id);
            Tasks.count(made, number(reward, "count", 1));
            if (number(reward, "random_bonus", 0) > 0) {
                report.add(Loss.REWARD_BONUS, where, id);
            }
            return made;
        });
    }

    private static Optional<JsonObject> experience(String field, double amount) {
        JsonObject made = typed("experience");
        made.addProperty(field, (int) amount);
        return amount >= 1 ? Optional.of(made) : Optional.empty();
    }

    private JsonObject command(JsonObject reward, String where) {
        String command = string(reward, "command").replaceFirst("^/", "").replace("{p}", "@s");
        if (command.matches(".*\\{(x|y|z|quest|chapter|team|team_id|long_team_id|member_count|online_member_count)}.*")) {
            report.add(Loss.COMMAND, where, command);
        }
        return command(command, reward, SURPRISE, where);
    }

    private JsonObject command(String command, JsonObject reward, Line otherwise, String where) {
        JsonObject made = typed("command");
        made.addProperty("command", command);
        label(made, reward, folder.title("reward", reward), otherwise, where);
        return made;
    }

    private Optional<JsonObject> advancement(JsonObject reward, String where) {
        String id = string(reward, "advancement");
        if (!game.has(Game.Kind.ADVANCEMENT, id)) {
            report.add(Loss.REWARD, where, id);
            return Optional.empty();
        }
        String command = "advancement grant @s only " + id + " " + string(reward, "criterion");
        return Optional.of(command(command.strip(), reward, game.name(Game.Kind.ADVANCEMENT, id), where));
    }

    private Optional<JsonObject> choice(JsonObject reward, String where) {
        JsonObject table = folder.table(reward);
        JsonObject options = new JsonObject();
        Names names = new Names();
        for (JsonObject entry : table == null ? List.<JsonObject>of() : objects(table, "rewards")) {
            if (type(entry).equals("choice")) {
                report.add(Loss.REWARD, where, type(entry));
            } else {
                convert(entry, where).ifPresent(made -> options.add(names.take(made.name, "option"), made.reward));
            }
        }
        if (options.isEmpty()) {
            report.add(Loss.REWARD, where, type(reward));
            return Optional.empty();
        }
        JsonObject made = typed("choice");
        made.add("options", options);
        String own = folder.title("reward", reward);
        String title = own.isBlank() ? folder.title("reward_table", table) : own;
        if (!title.isBlank()) {
            PageFiller.put(made, "label", words.line(title, where));
        }
        return Optional.of(made);
    }

    private void label(JsonObject made, JsonObject looks, String title, Line otherwise, String where) {
        PageFiller.put(made, "label", title.isBlank() ? otherwise : words.line(title, where));
        String icon = ItemMatch.read(looks.get("icon")).id();
        if (game.has(Game.Kind.ITEM, icon)) {
            made.addProperty("icon", icon);
        }
    }

    private Optional<JsonObject> loot(JsonObject reward, boolean mayBeEmpty, String where) {
        JsonObject table = folder.table(reward);
        if (table == null) {
            report.add(Loss.REWARD, where, type(reward));
            return Optional.empty();
        }
        String title = folder.title("reward_table", table);
        String id = string(table, "id");
        double empty = mayBeEmpty ? number(table, "empty_weight", 0) : 0;
        String key = id + (empty > 0 ? "/empty" : "");
        String shown = title.isBlank() ? "" : words.line(title, where).text();
        String made = id.isEmpty() ? null : tableIds.get(key);
        if (made == null) {
            JsonObject file = table(table, empty, shown.isEmpty() ? where : shown);
            made = file.getAsJsonArray("pools").isEmpty() ? "" : book + "/" + tableNames.take(shown, id.isEmpty() ? "loot" : id);
            tableIds.put(key, made);
            if (!made.isEmpty()) {
                files.put(FtbImport.file("loot_table", made), file);
            }
        }
        if (made.isEmpty()) {
            report.add(Loss.REWARD, where, shown.isEmpty() ? type(reward) : shown);
            return Optional.empty();
        }
        JsonObject json = typed("loot_table");
        json.addProperty("loot_table", made);
        label(json, reward.has("icon") ? reward : table, title, SURPRISE, where);
        return Optional.of(json);
    }

    private JsonObject table(JsonObject table, double empty, String where) {
        List<JsonObject> entries = objects(table, "rewards");
        boolean whole = empty == Math.rint(empty) && entries.stream().allMatch(entry -> number(entry, "weight", 1) == Math.rint(number(entry, "weight", 1)));
        JsonArray pools = new JsonArray();
        JsonArray drawn = new JsonArray();
        for (JsonObject entry : entries) {
            if (!type(entry).equals("item")) {
                report.add(Loss.TABLE_ENTRY, where, type(entry));
                continue;
            }
            Optional<JsonObject> item = itemId(entry, where).map(id -> entry(entry, id));
            double weight = number(entry, "weight", 1);
            if (item.isPresent() && weight == 0) {
                JsonArray alone = new JsonArray();
                alone.add(item.get());
                pools.add(pool(alone, 1));
            } else if (item.isPresent()) {
                item.get().addProperty("weight", weight(weight, whole));
                drawn.add(item.get());
            }
        }
        if (!drawn.isEmpty()) {
            if (empty > 0) {
                JsonObject nothing = new JsonObject();
                nothing.addProperty("type", "minecraft:empty");
                nothing.addProperty("weight", weight(empty, whole));
                drawn.add(nothing);
            }
            pools.add(pool(drawn, Math.max(1, (int) number(table, "loot_size", 1))));
        }
        JsonObject file = new JsonObject();
        file.addProperty("type", "minecraft:advancement_reward");
        file.add("pools", pools);
        return file;
    }

    private static int weight(double weight, boolean whole) {
        return whole ? (int) weight : Math.max(1, (int) Math.round(weight * WEIGHT_STEPS));
    }

    private static JsonObject pool(JsonArray entries, int rolls) {
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", rolls);
        pool.add("entries", entries);
        return pool;
    }

    private static JsonObject entry(JsonObject reward, String id) {
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", id);
        int count = (int) Math.max(1, number(reward, "count", 1));
        int bonus = (int) number(reward, "random_bonus", 0);
        if (count > 1 || bonus > 0) {
            JsonObject function = new JsonObject();
            function.addProperty("function", "minecraft:set_count");
            if (bonus > 0) {
                JsonObject range = new JsonObject();
                range.addProperty("type", "minecraft:uniform");
                range.addProperty("min", count);
                range.addProperty("max", count + bonus);
                function.add("count", range);
            } else {
                function.addProperty("count", count);
            }
            JsonArray functions = new JsonArray();
            functions.add(function);
            entry.add("functions", functions);
        }
        return entry;
    }
}
