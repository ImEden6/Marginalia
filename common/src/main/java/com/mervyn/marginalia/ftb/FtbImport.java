package com.mervyn.marginalia.ftb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Markup;
import com.mervyn.marginalia.core.Spot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.mervyn.marginalia.ftb.LooseJson.*;

public class FtbImport {

    private static final int LINE_HEIGHT = 10;
    private static final int TITLE_GAP = 4;
    private static final int POCKET_HEIGHT = 28;
    private static final int REWARD_SPACING = 18;
    private static final int REWARDS_ACROSS = 4;
    private static final int HEADER_ROOM = 500;
    private static final String LOCKED = "First: ";

    private final FtbFolder folder;
    private final Game game;
    private final String book;
    private final int schema;
    private final int longest;
    private final Report report = new Report();
    private final Map<String, JsonObject> files = new TreeMap<>();
    private final Words words;
    private final Tasks tasks;
    private final Rewards rewards;
    private final Map<String, Page> pages = new HashMap<>();
    private final Map<String, String> questOfTask = new HashMap<>();
    private final List<Chapter> chapters = new ArrayList<>();
    private int quests;

    private static class Chapter {

        private final JsonObject source;
        private final Line title;
        private final String path;
        private final List<Page> pages = new ArrayList<>();
        private final Names spreads = new Names();

        private Chapter(JsonObject source, Line title, String path) {
            this.source = source;
            this.title = title;
            this.path = path;
        }

        private String path(int part) {
            return part == 0 ? path : path + "_" + (part + 1);
        }
    }

    private static class Page {

        private final Chapter chapter;
        private final JsonObject source;
        private final Line title;
        private final String shown;
        private final String name;
        private final List<String> needs = new ArrayList<>();
        private JsonObject quest;
        private List<JsonObject> spreads;
        private int part;

        private Page(Chapter chapter, JsonObject source, Line title, String shown, String name) {
            this.chapter = chapter;
            this.source = source;
            this.title = title;
            this.shown = shown;
            this.name = name;
        }
    }

    public FtbImport(FtbFolder folder, Game game, String book, int schema, int longest) {
        this.folder = folder;
        this.game = game;
        this.book = book;
        this.schema = schema;
        this.longest = longest;
        words = new Words(game, report);
        tasks = new Tasks(folder, game, words, report, files, book);
        rewards = new Rewards(folder, game, tasks, words, report, files, book);
    }

    public Report report() {
        return report;
    }

    public int chapters() {
        return chapters.size();
    }

    public int quests() {
        return quests;
    }

    static String file(String kind, String id) {
        int colon = id.indexOf(':');
        return id.substring(0, colon) + "/" + kind + "/" + id.substring(colon + 1) + ".json";
    }

    public Map<String, JsonObject> run() {
        Names paths = new Names();
        for (JsonObject source : folder.chapters()) {
            Line title = words.line(folder.title("chapter", source), string(source, "filename"));
            if (flag(source, "always_invisible", false)) {
                report.add(Loss.CHAPTER_HIDDEN, game.plain(title));
                continue;
            }
            Chapter chapter = new Chapter(source, title, book + "/" + paths.take(string(source, "filename"), string(source, "id")));
            chapters.add(chapter);
            find(chapter);
        }
        chapters.forEach(this::order);
        chapters.forEach(chapter -> chapter.pages.forEach(this::fill));
        chapters.forEach(this::split);
        JsonArray list = new JsonArray();
        chapters.forEach(chapter -> write(chapter, list));
        writeBook(list);
        return files;
    }

    private void find(Chapter chapter) {
        Names names = new Names();
        String where = game.plain(chapter.title);
        for (JsonObject source : objects(chapter.source, "quests")) {
            String own = folder.title("quest", source);
            List<JsonObject> inside = objects(source, "tasks");
            Line title = !own.isBlank() ? words.line(own, where + " > " + own)
                    : !inside.isEmpty() ? tasks.title(inside.getFirst())
                    : new Line(string(source, "id"), false);
            String shown = game.plain(title);
            Page page = new Page(chapter, source, title, where + " > " + shown, names.take(shown, "quest_" + string(source, "id")));
            chapter.pages.add(page);
            pages.put(string(source, "id"), page);
            inside.forEach(task -> questOfTask.put(string(task, "id"), string(source, "id")));
            quests++;
        }
        if (!objects(chapter.source, "images").isEmpty() || !objects(chapter.source, "quest_links").isEmpty()) {
            report.add(Loss.GRAPH, where);
        }
    }

    private void order(Chapter chapter) {
        Map<Page, Integer> depths = new HashMap<>();
        chapter.pages.forEach(page -> depth(page, depths));
        chapter.pages.sort(Comparator.<Page>comparingInt(depths::get)
                .thenComparingDouble(page -> number(page.source, "y", 0))
                .thenComparingDouble(page -> number(page.source, "x", 0)));
    }

    private int depth(Page page, Map<Page, Integer> depths) {
        if (depths.putIfAbsent(page, 0) != null) {
            return depths.get(page);
        }
        int depth = strings(page.source.get("dependencies")).stream().map(pages::get)
                .filter(needed -> needed != null && needed.chapter == page.chapter)
                .mapToInt(needed -> depth(needed, depths) + 1).max().orElse(0);
        depths.put(page, depth);
        return depth;
    }

    private void needs(Page page) {
        List<String> wanted = strings(page.source.get("dependencies"));
        String rule = string(page.source, "dependency_requirement");
        double enough = number(page.source, "min_required_dependencies", 0);
        if (wanted.size() > 1 && (rule.startsWith("one_") || enough > 0 && enough < wanted.size())) {
            report.add(Loss.NEEDS_ANY, page.shown);
            return;
        }
        if (rule.endsWith("_started")) {
            report.add(Loss.NEEDS_STARTED, page.shown);
        }
        for (String id : wanted) {
            String quest = questOfTask.getOrDefault(id, id);
            if (!pages.containsKey(quest)) {
                report.add(Loss.NEEDS_GONE, page.shown);
            } else if (!page.needs.contains(quest) && pages.get(quest) != page) {
                page.needs.add(quest);
            }
        }
    }

    private void fill(Page page) {
        needs(page);
        note(page, "can_repeat", Loss.REPEATABLE);
        note(page, "optional", Loss.OPTIONAL);
        note(page, "require_sequential_tasks", Loss.TASK_ORDER);
        if (List.of("invisible", "secret", "hide", "hide_until_deps_visible", "hide_until_deps_complete", "hide_details_until_startable", "hide_text_until_complete").stream()
                .anyMatch(field -> flag(page.source, field, false))) {
            report.add(Loss.QUEST_HIDDEN, page.shown);
        }
        String plain = game.plain(page.title);
        int height = TextSize.lines(plain, true, Spot.TEXT_WIDTH) * LINE_HEIGHT - 1 + TITLE_GAP;
        int locked = height + page.needs.stream().mapToInt(id -> PageFiller.height(LOCKED + game.plain(pages.get(id).title), false, Spot.TEXT_WIDTH)).sum();
        JsonObject objectives = new JsonObject();
        height += objectives(page, objectives);
        JsonObject given = new JsonObject();
        Names names = new Names();
        objects(page.source, "rewards").forEach(reward -> rewards.convert(reward, page.shown)
                .ifPresent(made -> given.add(names.take(made.name(), "reward"), made.reward())));
        if (!given.isEmpty()) {
            height += POCKET_HEIGHT + (given.size() - 1) / REWARDS_ACROSS * REWARD_SPACING;
        }
        int tallest = Math.max(height, locked);
        if (tallest > PageFiller.ROOM) {
            report.add(Loss.TOO_TALL, page.shown);
        }
        page.quest = new JsonObject();
        PageFiller.put(page.quest, "title", page.title);
        page.quest.add("objectives", objectives);
        if (!given.isEmpty()) {
            page.quest.add("rewards", given);
        }
        page.spreads = spreads(page, plain, tallest);
    }

    private void note(Page page, String field, Loss loss) {
        if (flag(page.source, field, false)) {
            report.add(loss, page.shown);
        }
    }

    private int objectives(Page page, JsonObject objectives) {
        List<JsonObject> all = objects(page.source, "tasks");
        List<JsonObject> needed = all.stream().filter(task -> !flag(task, "optional_task", false)).toList();
        if (needed.size() < all.size()) {
            report.add(Loss.TASK_OPTIONAL, page.shown);
        }
        double enough = number(page.source, "min_required_tasks", 0);
        if (enough > 0 && enough < needed.size()) {
            report.add(Loss.TASK_ANY, page.shown);
        }
        Names names = new Names();
        int height = 0;
        for (JsonObject task : needed) {
            Tasks.Made made = tasks.convert(task, page.name, page.title, page.shown);
            objectives.add(names.take(made.name(), "task"), made.objective());
            height += made.height();
        }
        if (objectives.isEmpty()) {
            JsonObject tick = new JsonObject();
            tick.addProperty("type", "checkmark");
            Tasks.Made made = tasks.convert(tick, page.name, page.title, page.shown);
            objectives.add("done", made.objective());
            height += made.height();
        }
        return height;
    }

    private List<JsonObject> spreads(Page page, String plain, int questHeight) {
        PageFiller filler = new PageFiller(page.name, questHeight);
        filler.heading(page.title, plain);
        String subtitle = String.join(" ", folder.lines("quest", page.source, "subtitle", "quest_subtitle"));
        if (!subtitle.isBlank()) {
            Line line = words.line(subtitle, page.shown);
            if (line.translate()) {
                filler.add(new Words.Piece.Key(line.text()));
            } else if (!line.text().isEmpty()) {
                StringBuilder text = new StringBuilder();
                Markup.parse(line.text()).forEach(run -> text.append(run.text()));
                filler.write(List.of(new Markup.Run(text.toString(), false, true, "")));
            }
        }
        words.pieces(folder.lines("quest", page.source, "description", "quest_desc"), page.shown).forEach(filler::add);
        String icon = ItemMatch.read(page.source.get("icon")).id();
        if (game.has(Game.Kind.ITEM, icon)) {
            filler.sketch(icon);
        } else {
            objects(page.source, "tasks").stream().flatMap(task -> tasks.item(task).stream()).findFirst().ifPresent(filler::sketch);
        }
        return filler.spreads(page.chapter.spreads::take, page.name);
    }

    private static int length(Page page) {
        return page.name.length() + page.quest.toString().length()
                + page.spreads.stream().mapToInt(spread -> spread.toString().length() + 1).sum()
                + page.needs.size() * (page.chapter.path.length() + page.name.length());
    }

    private void split(Chapter chapter) {
        int used = 0;
        int part = 0;
        for (Page page : chapter.pages) {
            int length = length(page);
            if (used > 0 && used + length > longest - HEADER_ROOM) {
                part++;
                used = 0;
            }
            used += length;
            page.part = part;
        }
    }

    private void write(Chapter chapter, JsonArray list) {
        int parts = chapter.pages.isEmpty() ? 0 : chapter.pages.getLast().part + 1;
        for (int part = 0; part < parts; part++) {
            int shown = part;
            List<Page> inside = chapter.pages.stream().filter(page -> page.part == shown).toList();
            JsonObject json = new JsonObject();
            json.addProperty("schema_version", schema);
            PageFiller.put(json, "title", part == 0 || chapter.title.translate() ? chapter.title : new Line(chapter.title.text() + " (" + (part + 1) + ")", false));
            String icon = ItemMatch.read(chapter.source.get("icon")).id();
            if (game.has(Game.Kind.ITEM, icon)) {
                json.addProperty("icon", icon);
            }
            JsonObject quests = new JsonObject();
            JsonArray spreads = new JsonArray();
            for (Page page : inside) {
                quests.add(page.name, quest(page));
                page.spreads.forEach(spreads::add);
            }
            json.add("quests", quests);
            json.add("spreads", spreads);
            files.put(file("marginalia/chapter", chapter.path(part)), json);
            list.add(chapter.path(part));
        }
    }

    private JsonObject quest(Page page) {
        JsonObject quest = new JsonObject();
        quest.add("title", page.quest.get("title"));
        if (!page.needs.isEmpty()) {
            JsonArray requires = new JsonArray();
            for (String id : page.needs) {
                Page needed = pages.get(id);
                boolean near = needed.chapter == page.chapter && needed.part == page.part;
                requires.add(near ? needed.name : needed.chapter.path(needed.part) + "#" + needed.name);
            }
            quest.add("requires", requires);
        }
        page.quest.entrySet().stream().filter(field -> !field.getKey().equals("title")).forEach(field -> quest.add(field.getKey(), field.getValue()));
        return quest;
    }

    private void writeBook(JsonArray list) {
        String title = folder.title("file", folder.data());
        if (title.isBlank()) {
            title = String.join(" ", strings(folder.texts().get("file.0000000000000001.title")));
        }
        JsonObject json = new JsonObject();
        json.addProperty("schema_version", schema);
        PageFiller.put(json, "title", title.isBlank() ? new Line(Game.readable(book), false) : words.line(title, title));
        json.add("chapters", list);
        json.addProperty("keep_on_death", !flag(folder.data(), "drop_book_on_death", false));
        if (flag(folder.data(), "default_reward_team", false)) {
            json.addProperty("rewards", "team");
        }
        String icon = ItemMatch.read(folder.data().get("icon")).id();
        if (game.has(Game.Kind.ITEM, icon)) {
            json.addProperty("patch", icon);
        }
        files.put(file("marginalia/book", book), json);
    }
}
