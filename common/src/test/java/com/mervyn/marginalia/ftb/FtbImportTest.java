package com.mervyn.marginalia.ftb;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Markup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FtbImportTest {

    private static final Game GAME = new Game() {

        @Override
        public boolean has(Kind kind, String id) {
            return id.replace("#", "").matches("(minecraft|c):.+");
        }

        @Override
        public Line name(Kind kind, String id) {
            return new Line(Game.readable(id), false);
        }

        @Override
        public String translate(String key) {
            return key.equals("pack.hello") ? "Hello &lthere" : null;
        }
    };

    @TempDir
    Path folder;

    private FtbImport made;
    private Map<String, JsonObject> files;

    private void convert(String data, String chapter, String language) throws IOException {
        convert(data, chapter, language, 300_000);
    }

    private void convert(String data, String chapter, String language, int longest) throws IOException {
        Files.createDirectories(folder.resolve("chapters"));
        Files.createDirectories(folder.resolve("reward_tables"));
        Files.createDirectories(folder.resolve("lang/en_us"));
        Files.writeString(folder.resolve("data.snbt"), data);
        Files.writeString(folder.resolve("chapters/first.snbt"), chapter);
        Files.writeString(folder.resolve("lang/en_us/quest.snbt"), language);
        Files.writeString(folder.resolve("reward_tables/one.snbt"), """
                {
                	id: "0000000000000AAA"
                	loot_size: 2
                	title: "&6Ores"
                	rewards: [
                		{ id: "1", item: "minecraft:coal", count: 4, random_bonus: 2, weight: 0.5f }
                		{ id: "2", item: { id: "minecraft:diamond", Count: 1b } }
                		{ id: "3", item: "minecraft:stick", weight: 0.0f }
                		{ id: "4", type: "xp", xp: 5 }
                	]
                }""");
        made = new FtbImport(FtbFolder.read(folder), GAME, "pack:guide", 1, longest);
        files = made.run();
    }

    private JsonObject chapter() {
        return files.get("pack/marginalia/chapter/guide/first.json");
    }

    private JsonObject quest(String name) {
        return chapter().getAsJsonObject("quests").getAsJsonObject(name);
    }

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void readsAllThreeFormats() {
        JsonObject expected = json("{\"id\": \"A\", \"x\": -1.5, \"big\": 5196609362437981000, \"on\": true, \"list\": [1, 2], \"in\": {\"b:c\": \"it's\"}}");
        assertEquals(expected.toString(), LooseJson.read("""
                {
                	id: "A"
                	x: -1.5d
                	big: 5196609362437981000L
                	on: true
                	# a comment
                	list: [I; 1, 2]
                	in: { "b:c": "it's" }
                }""").toString());
        assertEquals(expected.toString(), LooseJson.read("""
                {
                  id: "A",
                  x: -1.5,
                  big: 5196609362437981000, // a comment
                  on: true, /* another */
                  list: [1, 2,],
                  "in": { 'b:c': 'it\\'s' },
                }""").toString());
        assertThrows(IllegalArgumentException.class, () -> LooseJson.read("{ id: \"A\""));
        assertThrows(IllegalArgumentException.class, () -> LooseJson.read("{ id: \"A"));
        assertThrows(IllegalArgumentException.class, () -> LooseJson.read("{ id \"A\" }"));
    }

    @Test
    void writesMarkupThatReadsTheSame() {
        for (List<Markup.Run> runs : List.of(
                List.of(new Markup.Run("plain ", false, false, ""), new Markup.Run("bold", true, false, ""), new Markup.Run(" 2 * 3", false, false, "")),
                List.of(new Markup.Run("a", false, true, ""), new Markup.Run("b", true, true, ""), new Markup.Run("c", true, false, "")),
                List.of(new Markup.Run("a", false, true, ""), new Markup.Run("b", true, false, ""), new Markup.Run("c", false, true, ""), new Markup.Run(" d", false, false, "")),
                List.of(new Markup.Run("not a [link](here) \\ no", false, false, "")))) {
            assertEquals(runs, Markup.parse(Markup.write(runs)));
        }
    }

    @Test
    void convertsAChapter() throws IOException {
        convert("{ title: \"My pack\", icon: \"minecraft:apple\", default_consume_items: false }", """
                {
                	id: "C1"
                	filename: "first"
                	title: "&aFirst &lsteps"
                	icon: "minecraft:grass_block"
                	quests: [
                		{
                			id: "B2", x: 1.0d, y: 0.0d
                			dependencies: ["A1"]
                			title: "Second"
                			tasks: [
                				{ id: "T2", type: "kill", entity: "minecraft:zombie", value: 5L }
                				{ id: "T3", type: "fluid", fluid: "minecraft:lava", value: 1000L }
                				{ id: "T4", type: "item", item: { Count: 1b, id: "itemfilters:or", tag: { items: [{ Count: 1b, id: "minecraft:apple" }, { Count: 1b, id: "minecraft:bread" }] } } }
                				{ id: "T5", type: "item", item: { Count: 1b, id: "itemfilters:tag", tag: { value: "minecraft:logs" } }, title: "Any log" }
                				{ id: "T6", type: "item", item: "gone:thing" }
                			]
                			rewards: [
                				{ id: "R1", type: "random", table_id: 2730L }
                				{ id: "R2", type: "choice", table_id: 2730L }
                				{ id: "R3", type: "command", command: "/say {p}" }
                			]
                		}
                		{
                			id: "A1", x: 5.0d, y: 9.0d
                			description: ["{pack.hello}", "", "Line &oone&r", "line two", "{image:minecraft:textures/block/stone.png width:200 height:100 align:center}", "{pack.unknown}"]
                			tasks: [{ id: "T1", type: "item", item: "minecraft:oak_log", count: 8L }]
                			rewards: [{ id: "R", item: "minecraft:bread", count: 3 }, { id: "Q", type: "xp", xp: 10 }]
                		}
                	]
                }""", "{ }");
        assertEquals(json("""
                {"schema_version": 1, "title": "My pack", "chapters": ["pack:guide/first"], "keep_on_death": true, "patch": "minecraft:apple"}"""),
                files.get("pack/marginalia/book/guide.json"));
        assertEquals("First steps", chapter().get("title").getAsString());
        assertEquals(List.of("oak_log", "second"), List.copyOf(chapter().getAsJsonObject("quests").keySet()));
        assertEquals(json("""
                {"title": "Oak log",
                 "objectives": {"oak_log": {"type": "marginalia:item", "item": "minecraft:oak_log", "count": 8}},
                 "rewards": {"bread": {"type": "marginalia:item", "item": "minecraft:bread", "count": 3}, "xp": {"type": "marginalia:experience", "points": 10}}}"""), quest("oak_log"));
        assertEquals(json("""
                {"title": "Second", "requires": ["oak_log"],
                 "objectives": {
                   "zombie": {"type": "marginalia:stat", "stat": "minecraft:killed", "of": "minecraft:zombie", "count": 5},
                   "fluid_1000": {"type": "marginalia:checkmark", "label": "Fluid 1000"},
                   "apple": {"type": "marginalia:item", "item": "#pack:guide/second"},
                   "any_log": {"type": "marginalia:item", "item": "#minecraft:logs", "label": "Any log"},
                   "thing": {"type": "marginalia:checkmark", "label": "Thing"}},
                 "rewards": {
                   "random": {"type": "marginalia:loot_table", "loot_table": "pack:guide/ores", "label": "Ores"},
                   "command": {"type": "marginalia:command", "command": "say @s", "label": {"translate": "marginalia.reward.surprise"}}}}"""), quest("second"));
        assertEquals(json("{\"values\": [\"minecraft:apple\", \"minecraft:bread\"]}"), files.get("pack/tags/item/guide/second.json"));
        assertEquals(json("""
                {"type": "minecraft:advancement_reward", "pools": [
                  {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:stick"}]},
                  {"rolls": 2, "entries": [
                    {"type": "minecraft:item", "name": "minecraft:coal", "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 4, "max": 6}}], "weight": 50},
                    {"type": "minecraft:item", "name": "minecraft:diamond", "weight": 100}]}]}"""), files.get("pack/loot_table/guide/ores.json"));
        assertEquals(json("""
                {"id": "oak_log", "left": [
                  {"type": "heading", "text": "Oak log"},
                  {"type": "text", "text": "Hello **there**"},
                  {"type": "text", "text": "Line *one*\\nline two"},
                  {"type": "image", "texture": "minecraft:textures/block/stone.png", "width": 100, "height": 50}],
                 "right": [{"type": "text", "text": {"translate": "pack.unknown"}}, {"type": "quest", "quest": "oak_log"}]}"""), chapter().getAsJsonArray("spreads").get(0));
        for (Loss loss : List.of(Loss.TASK, Loss.NOT_IN_GAME, Loss.REWARD, Loss.TABLE_ENTRY, Loss.TEXT_KEY)) {
            assertEquals(1, made.report().count(loss), loss.name());
        }
        assertEquals(5, made.report().size());
    }

    @Test
    void takesTextsFromTheLanguageFolder() throws IOException {
        convert("{ }", """
                { id: "C1", filename: "first", quests: [
                  { id: "A1", dependency_requirement: "one_completed", dependencies: ["B1", "B2"], tasks: [
                    { id: "T1", type: "item", item: { id: "ftbfiltersystem:smart_filter", components: { "ftbfiltersystem:filter": "or(item(minecraft:apple)item_tag(c:foods))" } } },
                    { id: "T2", type: "item", item: { id: "ftbfiltersystem:smart_filter", components: { "ftbfiltersystem:filter": "and(mod(create)item_tag(c:foods))" } } },
                    { id: "T3", type: "item", item: { id: "ftbquests:missing_item", components: { "ftbquests:missing_item": "minecraft:stone" } } },
                    { id: "T4", type: "location", dimension: "minecraft:overworld", position: [1, 2, 3], size: [10, 10, 10] }] }
                ] }""", "{ chapter.C1.title: \"Named\", quest.A1.title: \"Look, a \\\\&\", quest.A1.quest_desc: [\"One\\\\n\\\\nTwo\"], task.T1.title: \"Something to eat\" }");
        assertEquals("Named", chapter().get("title").getAsString());
        assertEquals(json("""
                {"title": "Look, a &", "objectives": {
                  "something_to_eat": {"type": "marginalia:item", "item": "#pack:guide/look_a", "label": "Something to eat"},
                  "smart_filter": {"type": "marginalia:checkmark", "label": "Smart filter"},
                  "stone": {"type": "marginalia:item", "item": "minecraft:stone"},
                  "location": {"type": "marginalia:location", "label": "Location", "location": {
                    "dimension": "minecraft:overworld", "position": {"x": {"min": 1.0, "max": 11.0}, "y": {"min": 2.0, "max": 12.0}, "z": {"min": 3.0, "max": 13.0}}}}}}"""), quest("look_a"));
        assertEquals(3, chapter().getAsJsonArray("spreads").get(0).getAsJsonObject().getAsJsonArray("left").asList().stream()
                .filter(widget -> !widget.getAsJsonObject().get("type").getAsString().equals("item")).count());
        assertEquals(1, made.report().count(Loss.NEEDS_ANY));
        assertEquals(1, made.report().count(Loss.FILTER));
    }

    @Test
    void splitsLongChaptersAndTexts() throws IOException {
        StringBuilder quests = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            quests.append("{ id: \"Q").append(i).append("\", title: \"Quest ").append(i).append("\", y: ").append(i)
                    .append(", dependencies: [").append(i == 0 ? "" : "\"Q" + (i - 1) + "\"").append("], description: [\"").append("some words ".repeat(150)).append("\"] }\n");
        }
        convert("{ }", "{ id: \"C1\", filename: \"first\", quests: [" + quests + "] }", "{ }", 10_000);
        assertEquals(5, files.get("pack/marginalia/book/guide.json").getAsJsonArray("chapters").size());
        files.values().forEach(file -> assertTrue(file.toString().length() < 10_000));
        JsonObject second = files.get("pack/marginalia/chapter/guide/first_2.json");
        String start = second.getAsJsonObject("quests").keySet().iterator().next();
        assertEquals("pack:guide/first#quest_3", second.getAsJsonObject("quests").getAsJsonObject(start).getAsJsonArray("requires").get(0).getAsString());
        StringBuilder text = new StringBuilder();
        for (String side : List.of("left", "right")) {
            chapter().getAsJsonArray("spreads").get(0).getAsJsonObject().getAsJsonArray(side).forEach(widget -> {
                if (widget.getAsJsonObject().get("type").getAsString().equals("text")) {
                    text.append(widget.getAsJsonObject().get("text").getAsString()).append('|');
                }
            });
        }
        assertEquals(2, text.chars().filter(c -> c == '|').count());
    }
}
