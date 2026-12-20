package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.client.Moments;
import com.mervyn.marginalia.client.PageWriter;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.ftb.TextSize;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.LootTable;
import org.apache.commons.io.file.PathUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class ImportTest implements FabricClientGameTest {

    private static final String BOOK = "mypack:lantern";
    private static final Path SOURCE = FabricLoader.getInstance().getConfigDir().resolve("ftbquests/quests");

    @Override
    public void runTest(ClientGameTestContext context) {
        copyQuests();
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(world -> world.setAllowCommands(true)).create()) {
            String wrong = context.computeOnClient(minecraft -> IntStream.range(' ', 127).mapToObj(c -> String.valueOf((char) c))
                    .filter(letter -> minecraft.font.width(letter) != TextSize.width(letter.charAt(0)))
                    .map(letter -> letter + " is " + minecraft.font.width(letter)).collect(Collectors.joining(", ")));
            check("the widths of letters match the font, but " + wrong, wrong.isEmpty());
            context.runOnClient(minecraft -> minecraft.player.connection.sendCommand("marginalia import " + BOOK));
            context.waitFor(minecraft -> ClientLibrary.library().books().containsKey(BOOK), 1200);
            context.waitTicks(20);
            context.takeScreenshot("import_done");
            List<String> problems = BookFiles.loaded().problems();
            check("no problems, but got " + problems, problems.isEmpty());
            check("every page has room, except " + tooFull(context), tooFull(context).isEmpty());
            Path pack = game.getServer().computeOnServer(server -> server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("mypack_lantern"));
            String report = FileWatchTest.read(pack.resolve("import.txt"));
            check("the report has sentences: " + report, report.contains("Things this game doesn't have") && !report.contains("marginalia.import"));
            check("the reward table loads", game.getServer().computeOnServer(server -> server.reloadableRegistries()
                    .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse("mypack:lantern/miners_scraps"))) != LootTable.EMPTY));

            game.getServer().runCommand("clear @a");
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"" + BOOK + "\"]");
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(15);
            context.takeScreenshot("import_index");
            for (int i = 1; i <= 5; i++) {
                context.getInput().pressKey(InputConstants.KEY_RIGHT);
                context.waitTicks(20);
                context.takeScreenshot("import_page_" + i);
            }
            context.setScreen(() -> null);

            game.getServer().runCommand("give @a minecraft:birch_log 8");
            context.waitFor(minecraft -> ClientLibrary.progress(quest("start#something_to_build_with")).complete(), 200);
            game.getServer().runCommand("give @a minecraft:torch 16");
            game.getServer().runCommand("give @a minecraft:stone_pickaxe");
            context.waitFor(minecraft -> ClientLibrary.progress(quest("start#into_the_dark")).count("a_pickaxe_that_can_take_iron") == 1, 200);

            context.runOnClient(minecraft -> minecraft.player.connection.sendCommand("marginalia import mypack:lantern"));
            context.waitTicks(10);
            context.takeScreenshot("import_twice");
        } finally {
            delete();
        }
    }

    private static String quest(String name) {
        return BOOK + "/" + name;
    }

    private static List<PageRef> tooFull(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            Library library = ClientLibrary.library();
            PageWriter writer = new PageWriter(minecraft.font, library, new Moments(), page -> {
            });
            return library.books().get(BOOK).chapters().stream()
                    .flatMap(chapter -> library.chapters().get(chapter).spreads().stream().map(spread -> new PageRef(chapter, spread.id())))
                    .filter(page -> writer.spread(page).stream().anyMatch(side -> side.isOverfull()))
                    .toList();
        });
    }

    private static void copyQuests() {
        Path sample = FabricLoader.getInstance().getModContainer("marginalia-gametest").orElseThrow().findPath("ftbquests").orElseThrow();
        try {
            delete();
            Files.createDirectories(SOURCE.getParent());
            PathUtils.copyDirectory(sample, SOURCE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete() {
        try {
            if (Files.exists(SOURCE)) {
                PathUtils.deleteDirectory(SOURCE);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void check(String what, boolean holds) {
        BookScreenTest.check(what, holds);
    }
}
