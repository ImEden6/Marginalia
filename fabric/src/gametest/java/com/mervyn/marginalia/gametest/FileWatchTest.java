package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.network.SavePayload;
import com.mervyn.marginalia.platform.Services;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class FileWatchTest implements FabricClientGameTest {

    private static final String CHAPTER = "fieldnotes:journal/first_steps";
    private static final String HALF = "{\"schema_version\": 1, \"title\": \"Half\", \"spreads\": [";

    private ClientGameTestContext context;
    private Path file;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(world -> world.setAllowCommands(true)).create()) {
            Path pack = game.getServer().computeOnServer(server -> server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("edited"));
            file = pack.resolve("data/fieldnotes/marginalia/chapter/journal/first_steps.json");
            BookScreenTest.writeEdit(pack);
            game.getServer().runCommand("reload");
            waitForTitle("Edited");
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"fieldnotes:journal\"]");
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(5);
            context.getInput().pressKey(InputConstants.KEY_HOME);
            context.waitTicks(15);
            context.getInput().pressKey(InputConstants.KEY_D);
            context.waitTicks(15);

            String edited = read(file);
            write(edited.replace("Edited", "By hand"));
            waitForTitle("By hand");
            context.waitTicks(3);
            check("the book stays open", context.computeOnClient(minecraft -> minecraft.screen instanceof BookScreen));
            context.takeScreenshot("watched_by_hand");

            write(HALF);
            context.waitFor(minecraft -> BookFiles.loaded().problems().stream().anyMatch(problem -> problem.contains("first_steps.json")), 100);
            context.waitTicks(10);
            check("a broken file keeps its last version", title().equals("By hand"));
            check("the book is still open", context.computeOnClient(minecraft -> minecraft.screen instanceof BookScreen));
            game.getServer().runCommand("gamemode creative @a");
            context.waitFor(minecraft -> minecraft.player.canUseGameMasterBlocks());
            context.runOnClient(minecraft -> {
                String source = ClientLibrary.source(FileKind.CHAPTER, CHAPTER);
                SavePayload.split(FileKind.CHAPTER, CHAPTER, source.hashCode(), source.replace("By hand", "Saved over it")).forEach(Services.NETWORK::toServer);
            });
            context.waitTicks(20);
            check("the editor doesn't save over a broken file", read(file).equals(HALF));
            context.setScreen(() -> null);
            context.waitTicks(3);
            context.takeScreenshot("watched_broken");

            write(edited.replace("Edited", "Mended"));
            waitForTitle("Mended");
            check("the problem is gone", BookFiles.loaded().problems().stream().noneMatch(problem -> problem.contains("first_steps.json")));

            Path extra = file.resolveSibling("extra.json");
            write(extra, edited.replace("Edited", "Extra"));
            context.waitFor(minecraft -> ClientLibrary.library().chapters().containsKey("fieldnotes:journal/extra"), 100);
            delete(extra);
            context.waitFor(minecraft -> !ClientLibrary.library().chapters().containsKey("fieldnotes:journal/extra"), 100);
        }
    }

    private String title() {
        return context.computeOnClient(minecraft -> ClientLibrary.library().chapters().get(CHAPTER).title().text());
    }

    private void waitForTitle(String title) {
        context.waitFor(minecraft -> ClientLibrary.library().chapters().get(CHAPTER).title().text().equals(title), 200);
    }

    static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void write(String text) {
        write(file, text);
    }

    static void write(Path file, String text) {
        try {
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void delete(Path file) {
        try {
            Files.delete(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void check(String what, boolean holds) {
        BookScreenTest.check(what, holds);
    }
}
