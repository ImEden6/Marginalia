package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.data.BookFiles;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;

public class FormatTest implements FabricClientGameTest {

    private static final Pattern EXAMPLE = Pattern.compile("`(data/\\S+\\.json)`\\s+```json\\R(.*?)```", Pattern.DOTALL);

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            write(game.getServer().computeOnServer(server -> server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("format")));
            game.getServer().runCommand("reload");
            context.waitFor(minecraft -> ClientLibrary.library().books().containsKey("mypack:guide"));
            check("the examples in FORMAT.md load", game.getServer().computeOnServer(server -> BookFiles.loaded().problems().isEmpty()));
            game.getServer().runCommand("clear @a");
            game.getServer().runCommand("marginalia give @a mypack:guide");
            context.waitFor(minecraft -> !minecraft.player.getMainHandItem().isEmpty());
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(5);
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(15);
            context.takeScreenshot("format");
            context.setScreen(() -> null);
        }
    }

    private static void write(Path pack) {
        try (InputStream page = FormatTest.class.getResourceAsStream("/FORMAT.md")) {
            Files.createDirectories(pack);
            Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"format\",\"min_format\":[101,0],\"max_format\":[101,1]}}");
            Matcher example = EXAMPLE.matcher(new String(page.readAllBytes(), StandardCharsets.UTF_8));
            while (example.find()) {
                Path file = pack.resolve(example.group(1));
                Files.createDirectories(file.getParent());
                Files.writeString(file, example.group(2));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
