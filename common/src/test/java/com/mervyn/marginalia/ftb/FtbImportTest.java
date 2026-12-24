package com.mervyn.marginalia.ftb;

import com.google.gson.JsonElement;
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
        public List<String> shownNames(String item) {
            return item.equals("#c:dials") ? List.of("Dial", "Dial that hasn't been set to anything yet, so turn it first") : List.of(Game.readable(item));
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
                				{ id: "T3", type: "custom", value: 1000L }
                				{ id: "T4", type: "item", item: { Count: 1b, id: "itemfilters:or", tag: { items: [{ Count: 1b, id: "minecraft:apple" }, { Count: 1b, id: "minecraft:bread" }] } } }
                				{ id: "T5", type: "item", item: { Count: 1b, id: "itemfilters:tag", tag: { value: "minecraft:logs" } }, title: "Any log" }
                				{ id: "T6", type: "item", item: "gone:thing" }
                			]
                			rewards: [
                				{ id: "R1", type: "random", table_id: 2730L }
                				{ id: "R2", type: "toast" }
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
                   "custom_1000": {"type": "marginalia:checkmark", "label": "Custom 1000"},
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
                  { id: "A1", tasks: [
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
        assertEquals(1, made.report().count(Loss.FILTER));
    }

    private JsonObject rules(String name) {
        JsonObject rules = quest(name).deepCopy();
        List.of("title", "objectives", "rewards").forEach(rules::remove);
        return rules;
    }

    private JsonObject objective(String task) throws IOException {
        convert("{ }", "{ id: \"C1\", filename: \"first\", quests: [{ id: \"Q\", title: \"Quest\", tasks: [" + task + "] }] }", "{ }");
        return quest("quest").getAsJsonObject("objectives").entrySet().iterator().next().getValue().getAsJsonObject();
    }

    private JsonObject reward(String reward) throws IOException {
        convert("{ }", "{ id: \"C1\", filename: \"first\", quests: [{ id: \"Q\", title: \"Quest\", rewards: [" + reward + "] }] }", "{ }");
        JsonObject quest = quest("quest");
        return quest.has("rewards") ? quest.getAsJsonObject("rewards").entrySet().iterator().next().getValue().getAsJsonObject() : null;
    }

    @Test
    void keepsRulesOfQuests() throws IOException {
        convert("{ progression_mode: \"flexible\" }", """
                { id: "C1", filename: "first", default_repeatable_quest: true, quests: [
                  { id: "A", title: "A", can_repeat: false, optional: true }
                  { id: "B", title: "B", can_repeat: false }
                  { id: "C", title: "C", can_repeat: false }
                  { id: "D", title: "D", dependencies: ["A", "B", "C"], dependency_requirement: "one_completed", repeat_cooldown: 90 }
                  { id: "E", title: "E", dependencies: ["A", "B", "C"], min_required_dependencies: 2, can_repeat: false, tasks: [{ id: "T", type: "kill", entity: "minecraft:zombie" }] }
                  { id: "F", title: "F", dependencies: ["A", "B"], min_required_dependencies: 2, can_repeat: false, progression_mode: "linear", tasks: [{ id: "T", type: "kill", entity: "minecraft:zombie" }] }
                  { id: "G", title: "G", dependencies: ["A", "gone"], dependency_requirement: "one_started", can_repeat: false }
                  { id: "H", title: "H", can_repeat: false, tasks: [{ id: "T", type: "kill", entity: "minecraft:zombie" }] }
                ] }""", "{ }");
        assertEquals(json("{\"optional\": true}"), rules("a"));
        assertEquals(json("{}"), rules("b"));
        assertEquals(json("{\"requires\": [\"a\", \"b\", \"c\"], \"requires_count\": 1, \"repeatable\": true, \"cooldown\": 90}"), rules("d"));
        assertEquals(json("{\"requires\": [\"a\", \"b\", \"c\"], \"requires_count\": 2, \"early_progress\": true}"), rules("e"));
        assertEquals(json("{\"requires\": [\"a\", \"b\"]}"), rules("f"));
        assertEquals(json("{\"requires\": [\"a\"]}"), rules("g"));
        assertEquals(json("{}"), rules("h"));
        assertEquals(1, made.report().count(Loss.NEEDS_STARTED));
        assertEquals(1, made.report().count(Loss.NEEDS_GONE));
        assertEquals(2, made.report().size());
    }

    @Test
    void hidesQuests() throws IOException {
        String look = "tasks: [{ id: \"T\", type: \"observation\", observe_type: 0, to_observe: \"minecraft:beacon\" }]";
        convert("{ }", """
                { id: "C1", filename: "first", hide_quest_details_until_startable: true, quests: [
                  { id: "A", title: "A", invisible: true, LOOK, description: ["TEXT"] }
                  { id: "B", title: "B", invisible: true, description: ["TEXT"] }
                  { id: "C", title: "C", dependencies: ["B"], hide_until_deps_complete: true, hide_text_until_complete: true }
                  { id: "D", title: "D", dependencies: ["B"], hide_until_deps_visible: true }
                  { id: "E", title: "E", dependencies: ["B", "C"], hide_until_deps_visible: true }
                  { id: "F", title: "F", dependencies: ["B", "C"], hide: true, dependency_requirement: "one_completed" }
                  { id: "G", title: "G", dependencies: ["A"] }
                  { id: "H", title: "H", hide_until_deps_complete: true }
                ] }""".replace("LOOK", look).replace("TEXT", "some words ".repeat(150)), "{ }");
        assertEquals(json("{\"hidden\": \"until_complete\"}"), rules("a"));
        for (String shown : List.of("b", "d", "f", "h")) {
            assertFalse(rules(shown).has("hidden"), shown);
        }
        for (String hidden : List.of("c", "e", "g")) {
            assertEquals("until_unlocked", rules(hidden).get("hidden").getAsString(), hidden);
        }
        List<JsonObject> spreads = chapter().getAsJsonArray("spreads").asList().stream().map(JsonElement::getAsJsonObject).toList();
        assertFalse(spreads.getFirst().has("quest"));
        assertEquals(List.of("a"), spreads.stream().filter(spread -> spread.has("quest")).map(spread -> spread.get("quest").getAsString()).distinct().toList());
        assertEquals(1, made.report().count(Loss.QUEST_HIDDEN));
        assertEquals(3, made.report().count(Loss.TEXT_HIDDEN));
        assertEquals(4, made.report().size());

        convert("{ }", """
                { id: "C1", filename: "first", hide_quest_until_deps_complete: true, quests: [
                  { id: "A", title: "A" }
                  { id: "B", title: "B", dependencies: ["A"] }
                  { id: "C", title: "C", dependencies: ["A"], hide_until_deps_complete: false }
                ] }""", "{ }");
        assertEquals(json("{\"requires\": [\"a\"], \"hidden\": \"until_unlocked\"}"), rules("b"));
        assertEquals(json("{\"requires\": [\"a\"]}"), rules("c"));
    }

    @Test
    void convertsTasks() throws IOException {
        assertEquals(json("{\"type\": \"marginalia:look_at\", \"block\": \"minecraft:beacon\"}"),
                objective("{ id: \"T\", type: \"observation\", observe_type: 0, to_observe: \"minecraft:beacon\" }"));
        assertEquals(json("{\"type\": \"marginalia:look_at\", \"block\": \"#c:ores\", \"label\": \"Ores\"}"),
                objective("{ id: \"T\", type: \"observation\", observation_type: \"block_tag\", to_observe: \"#forge:ores\" }"));
        assertEquals(json("{\"type\": \"marginalia:look_at\", \"entity\": \"minecraft:goat\", \"label\": \"A goat\", \"icon\": \"minecraft:goat_horn\"}"),
                objective("{ id: \"T\", type: \"observation\", observe_type: 5, to_observe: \"minecraft:goat\", title: \"A goat\", icon: \"minecraft:goat_horn\" }"));
        assertEquals(json("{\"type\": \"marginalia:look_at\", \"entity\": \"#minecraft:undead\", \"label\": \"Undead\"}"),
                objective("{ id: \"T\", type: \"observation\", observation_type: \"entity_type_tag\", to_observe: \"minecraft:undead\" }"));
        assertEquals(0, made.report().size());
        assertEquals(json("{\"type\": \"marginalia:look_at\", \"block\": \"minecraft:furnace\"}"),
                objective("{ id: \"T\", type: \"observation\", observe_type: 2, to_observe: \"minecraft:furnace[lit=true]\" }"));
        assertEquals(1, made.report().count(Loss.LOOK));
        objective("{ id: \"T\", type: \"observation\", observe_type: 4, to_observe: \"minecraft:furnace\" }");
        assertEquals(1, made.report().count(Loss.LOOK));
        assertEquals(json("{\"type\": \"marginalia:checkmark\", \"label\": \"Thing\"}"),
                objective("{ id: \"T\", type: \"observation\", observe_type: 0, to_observe: \"gone:thing\" }"));
        assertEquals(1, made.report().count(Loss.NOT_IN_GAME));
        assertEquals(json("{\"type\": \"marginalia:experience\", \"levels\": 5, \"consume\": true}"), objective("{ id: \"T\", type: \"xp\", value: 5L, points: false }"));
        assertEquals(json("{\"type\": \"marginalia:experience\", \"points\": 50, \"consume\": true}"), objective("{ id: \"T\", type: \"xp\", value: 50L, points: true }"));
        assertEquals(json("{\"type\": \"marginalia:tag\", \"tag\": \"pack_stage_two\", \"label\": \"Stage two\"}"), objective("{ id: \"T\", type: \"gamestage\", stage: \"pack:stage_two\" }"));
        assertEquals(json("{\"type\": \"marginalia:fluid\", \"fluid\": \"minecraft:lava\", \"amount\": 2000}"), objective("{ id: \"T\", type: \"fluid\", fluid: \"minecraft:lava\", amount: 2000L }"));
        assertEquals(json("{\"type\": \"marginalia:fluid\", \"fluid\": \"minecraft:lava\", \"amount\": 1000}"), objective("{ id: \"T\", type: \"fluid\", fluid: { id: \"minecraft:lava\", amount: 81000 } }"));
        assertEquals(json("{\"type\": \"marginalia:energy\", \"amount\": 1000}"), objective("{ id: \"T\", type: \"forge_energy\" }"));
        assertEquals(json("{\"type\": \"marginalia:energy\", \"amount\": 50000}"), objective("{ id: \"T\", type: \"energy\", value: 50000L }"));
        assertEquals(json("{\"type\": \"marginalia:stat\", \"stat\": \"minecraft:mined\", \"of\": \"minecraft:coal_ore\", \"count\": 16}"),
                objective("{ id: \"T\", type: \"questsadditions:break\", block_type: 0, block: \"minecraft:coal_ore\", value: 16L }"));
        assertEquals(0, made.report().size());
    }

    @Test
    void measuresTheNamesThePageShows() throws IOException {
        String fits = "{ id: \"C1\", filename: \"first\", quests: [{ id: \"Q\", title: \"Quest\", tasks: [" + "{ type: \"item\", item: \"minecraft:apple\" }, ".repeat(5) + "%s] }] }";
        convert("{ }", fits.formatted("{ type: \"item\", item: \"minecraft:dial\" }"), "{ }");
        assertEquals(0, made.report().count(Loss.TOO_TALL));
        convert("{ }", fits.formatted("{ type: \"item\", item: { id: \"ftbfiltersystem:smart_filter\", components: { \"ftbfiltersystem:filter\": \"item_tag(c:dials)\" } } }"), "{ }");
        assertEquals(1, made.report().count(Loss.TOO_TALL));
    }

    @Test
    void convertsRewards() throws IOException {
        assertEquals(json("""
                {"type": "marginalia:choice", "label": "Ores", "options": {
                  "coal": {"type": "marginalia:item", "item": "minecraft:coal", "count": 4},
                  "diamond": {"type": "marginalia:item", "item": "minecraft:diamond"},
                  "stick": {"type": "marginalia:item", "item": "minecraft:stick"},
                  "xp": {"type": "marginalia:experience", "points": 5}}}"""), reward("{ id: \"R\", type: \"choice\", table_id: 2730L }"));
        assertEquals(1, made.report().count(Loss.REWARD_BONUS));
        assertNull(reward("{ id: \"R\", type: \"choice\", table_id: 1L }"));
        assertEquals(1, made.report().count(Loss.REWARD));
        assertEquals(json("{\"type\": \"marginalia:command\", \"command\": \"tag @s add stage_two\", \"label\": {\"translate\": \"marginalia.reward.surprise\"}}"),
                reward("{ id: \"R\", type: \"gamestage\", stage: \"stage_two\" }"));
        assertEquals(json("{\"type\": \"marginalia:command\", \"command\": \"tag @s remove stage_two\", \"label\": \"Start again\"}"),
                reward("{ id: \"R\", type: \"gamestage\", stage: \"stage_two\", remove: true, title: \"Start again\" }"));
        assertEquals(json("{\"type\": \"marginalia:command\", \"command\": \"advancement grant @s only minecraft:story/root\", \"label\": \"Root\"}"),
                reward("{ id: \"R\", type: \"advancement\", advancement: \"minecraft:story/root\", criterion: \"\" }"));
        assertEquals(0, made.report().size());
        assertNull(reward("{ id: \"R\", type: \"currency\" }"));
        assertEquals(1, made.report().count(Loss.REWARD));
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
