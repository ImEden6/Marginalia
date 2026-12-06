package com.mervyn.marginalia.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.data.BookFiles;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;
import static com.mervyn.marginalia.gametest.BookScreenTest.hover;

public class AwkwardPackTest implements FabricClientGameTest {

    private static final String LOOT = "awkward:one#loot";
    private static final Map<String, String> BROKEN = Map.of(
            "unknown_icon", "{\"title\": \"A\", \"icon\": \"minecraft:oak_sapplin\", \"spreads\": []}",
            "air_icon", "{\"title\": \"A\", \"icon\": \"minecraft:air\", \"spreads\": []}",
            "air_reward", "{\"title\": \"A\", \"quests\": {\"q\": {\"title\": \"Q\", \"objectives\": {}, \"rewards\": {\"r\": {\"type\": \"marginalia:item\", \"item\": \"minecraft:air\"}}}}, \"spreads\": []}",
            "wide_note", "{\"title\": \"A\", \"spreads\": [{\"id\": \"s\", \"left\": [], \"right\": [{\"type\": \"note\", \"id\": \"n\", \"at\": [0, 20], \"picture\": {\"texture\": \"awkward:a.png\", \"width\": 160, \"height\": 20}}]}]}");

    private ClientGameTestContext context;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        context.getInput().resizeWindow(640, 480);
        context.runOnClient(minecraft -> {
            minecraft.options.guiScale().set(2);
            minecraft.resizeGui();
        });
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            write(game.getServer().computeOnServer(server -> server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("awkward")));
            game.getServer().runCommand("gamemode survival @a");
            game.getServer().runCommand("reload");
            context.waitFor(minecraft -> ClientLibrary.library().books().containsKey("awkward:book"));
            List<String> problems = game.getServer().computeOnServer(server -> List.copyOf(BookFiles.loaded().problems()));
            problems.forEach(problem -> System.out.println("PROBLEM " + problem));
            BROKEN.keySet().forEach(name -> check(name + " is reported", problems.stream().anyMatch(problem -> problem.contains(name))));
            check("the wide picture is reported", problems.stream().anyMatch(problem -> problem.contains("awkward:two") && problem.contains("140")));
            check("nothing else is", problems.size() == BROKEN.size() + 1);

            game.getServer().runCommand("clear @a");
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"awkward:book\"]");
            context.waitTicks(30);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(5);
            shot("index");
            hover(context, 292, 151);
            context.waitTicks(5);
            shot("long_note_tooltip");
            context.runOnClient(minecraft -> {
                minecraft.options.keyRight.setKey(InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_L));
                KeyMapping.resetMapping();
            });
            context.getInput().pressKey(InputConstants.KEY_L);
            context.waitTicks(15);
            context.waitFor(minecraft -> ClientLibrary.progress(LOOT).complete());
            shot("rewards");
            hover(context, 24, 60);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(4);
            shot("rewards_flying");
            context.waitFor(minecraft -> !ClientLibrary.progress(LOOT).claimed().isEmpty());
            context.waitTicks(30);
            shot("rewards_claimed");
            context.runOnClient(minecraft -> {
                minecraft.options.keyInventory.setKey(InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_LEFT));
                KeyMapping.resetMapping();
            });
            context.getInput().pressKey(InputConstants.KEY_LEFT);
            context.waitTicks(3);
            check("the inventory key closes the book first", context.computeOnClient(minecraft -> minecraft.screen == null));
        } finally {
            context.runOnClient(minecraft -> {
                minecraft.options.keyRight.setKey(minecraft.options.keyRight.getDefaultKey());
                minecraft.options.keyInventory.setKey(minecraft.options.keyInventory.getDefaultKey());
                KeyMapping.resetMapping();
            });
            context.getInput().resizeWindow(854, 480);
        }
    }

    private void shot(String name) {
        context.takeScreenshot("awkward_" + name);
    }

    private static void write(Path pack) {
        Path data = pack.resolve("data/awkward/marginalia");
        try {
            Files.createDirectories(data.resolve("chapter"));
            Files.createDirectories(data.resolve("book"));
            Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"awkward\",\"min_format\":[101,0],\"max_format\":[101,1]}}");
            for (Map.Entry<String, String> broken : BROKEN.entrySet()) {
                chapter(data, broken.getKey(), broken.getValue());
            }
            JsonArray chapters = new JsonArray();
            for (String name : List.of("one", "two", "three", "four", "five", "six", "seven", "eight")) {
                chapters.add("awkward:" + name);
                if (!name.equals("one")) {
                    chapter(data, name, """
                            {"title": "Chapter %1$s", "icon": "minecraft:stone", "spreads": [{"id": "s",
                             "left": [%2$s],
                             "right": [{"type": "note", "id": "n", "at": [100, 40], "text": "Note %1$s. This one goes on for a good while, so its tooltip has to wrap instead of running off the side of a small screen."}]}]}
                            """.formatted(name, name.equals("two") ? "{\"type\": \"image\", \"texture\": \"fieldnotes:textures/journal/oak_sketch.png\", \"width\": 140, \"height\": 20}" : ""));
                }
            }
            chapter(data, "one", """
                    {"title": "Loot", "icon": "minecraft:chest",
                     "quests": {"loot": {"title": "Seven rewards", "objectives": {"journal": {"type": "marginalia:item", "item": "marginalia:journal"}}, "rewards": {
                      "a": {"type": "marginalia:item", "item": "minecraft:apple"}, "b": {"type": "marginalia:item", "item": "minecraft:bread", "count": 3},
                      "c": {"type": "marginalia:item", "item": "minecraft:carrot"}, "d": {"type": "marginalia:item", "item": "minecraft:diamond"},
                      "e": {"type": "marginalia:item", "item": "minecraft:egg"}, "f": {"type": "marginalia:item", "item": "minecraft:feather"},
                      "g": {"type": "marginalia:command", "command": "giv @s stone", "label": "A typo"}}}},
                     "spreads": [{"id": "s", "left": [{"type": "quest", "quest": "loot"}, {"type": "text", "text": "Text below the rewards."}], "right": []}]}
                    """);
            JsonObject book = new JsonObject();
            book.addProperty("schema_version", 1);
            book.addProperty("title", "Awkward");
            book.add("chapters", chapters);
            Files.writeString(data.resolve("book/book.json"), book.toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void chapter(Path data, String name, String json) throws IOException {
        JsonObject chapter = JsonParser.parseString(json).getAsJsonObject();
        chapter.addProperty("schema_version", 1);
        Files.writeString(data.resolve("chapter/" + name + ".json"), chapter.toString());
    }
}
