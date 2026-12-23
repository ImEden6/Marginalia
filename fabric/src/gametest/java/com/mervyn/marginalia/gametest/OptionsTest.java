package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.editor.Entry;
import com.google.gson.JsonObject;
import com.mervyn.marginalia.quest.EnergyObjective;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;
import static com.mervyn.marginalia.gametest.BookScreenTest.hover;

public class OptionsTest implements FabricClientGameTest {

    private static final String CHAPTER = "options:book/options";

    private ClientGameTestContext context;
    private TestServerContext server;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(world -> world.setAllowCommands(true)).create()) {
            server = game.getServer();
            addPack(server.computeOnServer(running -> running.getWorldPath(LevelResource.DATAPACK_DIR).resolve("options")));
            server.runCommand("datapack list");
            server.runCommand("datapack enable \"file/options\"");
            context.waitFor(minecraft -> ClientLibrary.library().chapters().containsKey(CHAPTER), 400);
            List<String> problems = BookFiles.loaded().problems();
            check("nothing is broken, but got " + problems, problems.isEmpty());
            server.runCommand("clear @a");
            server.runCommand("give @a marginalia:journal[marginalia:book_id=\"options:book\"]");
            context.waitTicks(10);

            server.runOnServer(running -> List.of(Entry.OBJECTIVES, Entry.REWARDS, Entry.OPTIONS).forEach(list -> Entry.in(list).forEach(entry -> startsOut(list, entry))));
            check("energy is counted in E", context.computeOnClient(minecraft -> new EnergyObjective(1000, Optional.empty(), Optional.empty()).status(0).getString()).equals("Hand in\n0 / 1000 E"));
            lockedPages();
            earlyProgress();
            handIns();
            choice();
            repeating();
            hiddenPages();
            context.setScreen(() -> null);
        }
    }

    private static void startsOut(String list, Entry entry) {
        JsonObject options = new JsonObject();
        options.add("entry", entry.fresh("New"));
        JsonObject holder = new JsonObject();
        JsonObject objectives = new JsonObject();
        objectives.add("tick", Entry.TICK_OFF.fresh("New"));
        holder.add(Entry.OBJECTIVES, objectives);
        if (list.equals(Entry.OPTIONS)) {
            JsonObject choice = Entry.CHOICE.fresh("New");
            choice.add(list, options);
            JsonObject rewards = new JsonObject();
            rewards.add("choice", choice);
            holder.add(Entry.REWARDS, rewards);
        } else {
            holder.add(list, options);
        }
        holder.addProperty("title", "New");
        BookCodecs.quest(holder);
    }

    private void lockedPages() {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.getInput().pressKey(InputConstants.KEY_HOME);
        shot("index");
        turn();
        shot("locked");
        check("only two pages show", pages() == 2);
        context.setScreen(() -> null);
    }

    private void earlyProgress() {
        for (int i = 0; i < 5; i++) {
            context.getInput().holdKeyFor(options -> options.keyJump, 3);
            context.waitTicks(20);
        }
        context.waitFor(minecraft -> progress("any").count("jumps") == 5, 100);
        check("a locked quest can't be finished", !read("any").complete());

        server.runCommand("execute as @a at @s run setblock ~ ~1 ~3 minecraft:beacon");
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 0");
        context.waitFor(minecraft -> progress("look").count("beacon") == 1, 100);
        server.runCommand("execute as @a at @s run setblock ~ ~1 ~3 minecraft:air");
        server.runCommand("execute as @a at @s run summon minecraft:goat ~ ~ ~3 {NoAI:1b}");
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 20");
        context.waitFor(minecraft -> progress("look").complete(), 100);
        server.runCommand("kill @e[type=minecraft:goat]");
        context.waitFor(minecraft -> progress("any").complete(), 100);
        check("the first quest wasn't needed", !read("tag").complete());
        server.runCommand("tag @a add known");
        context.waitFor(minecraft -> progress("tag").complete(), 100);
    }

    private void handIns() {
        server.runCommand("experience add @a 8 levels");
        server.runCommand("give @a minecraft:lava_bucket");
        server.runCommand("give @a minecraft:lava_bucket");
        context.waitTicks(10);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.getInput().pressKey(InputConstants.KEY_HOME);
        turn();
        shot("open");
        turn();
        shot("pay");
        click(50, 42);
        context.waitFor(minecraft -> progress("pay").count("levels") == 5, 100);
        check("five levels are gone", onPlayer(player -> player.experienceLevel == 3));
        click(60, 76);
        context.waitFor(minecraft -> progress("pay").complete(), 100);
        check("two empty buckets are left", carries(Items.BUCKET, 2) && carries(Items.LAVA_BUCKET, 0));
        context.waitTicks(30);
        shot("claimable");
    }

    private void choice() {
        click(31, 109);
        shot("pick_first");
        check("nothing is handed out before a pick", read("pay").claimed().isEmpty());
        click(24, 147);
        click(44, 147);
        shot("picked");
        click(31, 109);
        context.waitFor(minecraft -> progress("pay").claimed().size() == 2, 100);
        check("only the picked tool came", carries(Items.IRON_PICKAXE, 1) && carries(Items.IRON_AXE, 0) && carries(Items.ARROW, 0) && carries(Items.BREAD, 1));
        context.waitTicks(30);
        shot("claimed");
    }

    private void repeating() {
        doDaily();
        check("the hidden pages turned up", pages() == 4);
        context.waitFor(minecraft -> progress("later").count("points") == 20, 100);
        click(170, 88);
        context.waitTicks(10);
        check("it can't start over yet", read("daily").complete());
        shot("waiting");
        context.waitTicks(120);
        shot("again");
        click(170, 88);
        context.waitFor(minecraft -> !progress("daily").complete(), 100);
        check("the hidden pages stay", pages() == 4);
        shot("started_over");
        doDaily();
        check("two rounds gave two apples", carries(Items.APPLE, 2));
    }

    private void doDaily() {
        server.runCommand("give @a minecraft:cobblestone 4");
        context.waitTicks(10);
        click(198, 42);
        context.waitFor(minecraft -> progress("daily").complete(), 100);
        context.waitTicks(20);
        click(175, 65);
        context.waitFor(minecraft -> progress("daily").claimed().size() == 1, 100);
        context.waitTicks(20);
    }

    private void hiddenPages() {
        turn();
        shot("story");
        server.runCommand("tag @a add secret");
        context.waitFor(minecraft -> progress("secret").complete(), 100);
        context.getInput().pressKey(InputConstants.KEY_HOME);
        context.waitTicks(20);
        shot("index_after");
        turn();
        shot("secret");
    }

    private void turn() {
        context.getInput().pressKey(InputConstants.KEY_RIGHT);
        context.waitTicks(15);
    }

    private void click(int pageX, int pageY) {
        hover(context, pageX, pageY);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    private void shot(String name) {
        context.waitTicks(15);
        context.takeScreenshot("options_" + name);
    }

    private static QuestProgress progress(String quest) {
        return ClientLibrary.progress(CHAPTER + "#" + quest);
    }

    private QuestProgress read(String quest) {
        return context.computeOnClient(minecraft -> progress(quest));
    }

    private long pages() {
        return context.computeOnClient(minecraft -> ClientLibrary.library().chapters().get(CHAPTER).spreads().stream()
                .filter(spread -> !ClientLibrary.library().isHidden(CHAPTER, spread, ClientLibrary::progress)).count());
    }

    private boolean onPlayer(Predicate<ServerPlayer> test) {
        return server.computeOnServer(running -> test.test(running.getPlayerList().getPlayers().getFirst()));
    }

    private boolean carries(Item item, int count) {
        return onPlayer(player -> player.getInventory().countItem(item) == count);
    }

    private static void addPack(Path pack) {
        Path sample = FabricLoader.getInstance().getModContainer("marginalia-gametest").orElseThrow().findPath("options.json").orElseThrow();
        try {
            Path files = pack.resolve("data/options/marginalia");
            Files.createDirectories(files.resolve("chapter/book"));
            Files.createDirectories(files.resolve("book"));
            Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"options\",\"min_format\":[101,0],\"max_format\":[101,1]}}");
            Files.writeString(files.resolve("book/book.json"), "{\"schema_version\": 1, \"title\": \"Options\", \"chapters\": [\"options:book/options\"]}");
            Files.writeString(files.resolve("chapter/book/options.json"), Files.readString(sample));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
