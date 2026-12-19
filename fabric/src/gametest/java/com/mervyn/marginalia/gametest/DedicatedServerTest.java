package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.network.AskToEditPayload;
import com.mervyn.marginalia.network.SavePayload;
import com.mervyn.marginalia.platform.Services;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;
import static com.mervyn.marginalia.gametest.BookScreenTest.hover;

public class DedicatedServerTest implements FabricClientGameTest {

    private static final String CHAPTER = "fieldnotes:journal/first_steps";
    private static final String LOGS = "fieldnotes:journal/first_steps#gather_logs";

    @Override
    public void runTest(ClientGameTestContext context) {
        if (FabricLoader.getInstance().isModLoaded("openpartiesandclaims")) {
            return;
        }
        try (TestDedicatedServerContext server = context.worldBuilder().createServer();
             TestServerConnection connection = server.connect()) {
            server.runCommand("op @a");
            server.runCommand("gamemode creative @a");
            context.waitFor(minecraft -> minecraft.player.canUseGameMasterBlocks());
            String before = context.computeOnClient(minecraft -> ClientLibrary.source(FileKind.CHAPTER, CHAPTER));
            context.runOnClient(minecraft -> {
                Services.NETWORK.toServer(new AskToEditPayload());
                SavePayload.split(FileKind.CHAPTER, CHAPTER, before.hashCode(), before.replace("\"spreads\"", "\"extra\":1,\"spreads\"")).forEach(Services.NETWORK::toServer);
            });
            context.waitTicks(20);
            check("a server has to allow editing first", server.computeOnServer(running -> BookFiles.loaded().chapters().get(CHAPTER).equals(before)));
            check("the editor stays shut", context.computeOnClient(minecraft -> minecraft.screen == null));
            check("this is a dedicated server", server.computeOnServer(running -> running.isDedicatedServer()));
            check("progress starts empty", context.computeOnClient(minecraft -> !ClientLibrary.progress(LOGS).complete()));
            server.runCommand("gamemode survival @a");
            server.runCommand("give @a marginalia:journal[marginalia:book_id=\"fieldnotes:journal\"]");
            context.waitTicks(10);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_HOME);
            context.waitTicks(15);
            context.takeScreenshot("server_index");

            hover(context, 284, 170);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(15);
            context.takeScreenshot("server_corner_clicked");

            server.runCommand("give @a minecraft:oak_log 8");
            context.waitFor(minecraft -> ClientLibrary.progress(LOGS).complete());
            hover(context, 144 + 28, 62);
            context.waitTicks(3);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(minecraft -> !ClientLibrary.progress(LOGS).claimed().isEmpty());
            check("the axe arrived", server.computeOnServer(running ->
                    running.getPlayerList().getPlayers().getFirst().getInventory().contains(stack -> stack.is(Items.STONE_AXE))));

            BookScreenTest.writeEdit(server.computeOnServer(running -> running.getWorldPath(LevelResource.DATAPACK_DIR).resolve("edited")));
            server.runCommand("reload");
            context.waitFor(minecraft -> ClientLibrary.library().chapters().get("fieldnotes:journal/first_steps").title().text().equals("Edited"));
            context.waitTicks(5);
            check("the book is still open", context.computeOnClient(minecraft -> minecraft.screen instanceof BookScreen));
            check("progress survived the reload", context.computeOnClient(minecraft -> ClientLibrary.progress(LOGS).complete()));
            context.takeScreenshot("server_after_reload");
            Path file = server.computeOnServer(running -> running.getWorldPath(LevelResource.DATAPACK_DIR).resolve("edited/data/fieldnotes/marginalia/chapter/journal/first_steps.json"));
            FileWatchTest.write(file, FileWatchTest.read(file).replace("\"Edited\"", "\"By hand\""));
            context.waitTicks(60);
            check("files are only watched where editing is allowed", server.computeOnServer(running -> BookFiles.loaded().library().chapters().get(CHAPTER).title().text().equals("Edited")));
            context.setScreen(() -> null);
        }
    }
}
