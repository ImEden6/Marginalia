package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.data.BookFiles;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class BookScreenTest implements FabricClientGameTest {

    private static final String LOGS = "fieldnotes:journal/first_steps#gather_logs";
    private static final String IRON = "fieldnotes:journal/underground#iron_toll";

    private ClientGameTestContext context;
    private TestInput input;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        input = context.getInput();
        context.runOnClient(minecraft -> minecraft.options.guiScale().set(3));
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            game.getServer().runCommand("gamemode survival @a");
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"fieldnotes:journal\"]");
            context.waitTicks(10);
            input.pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(3);
            shot("index");

            input.pressKey(InputConstants.KEY_D);
            for (int i = 1; i <= 4; i++) {
                context.waitTicks(1);
                shot("turning_" + i);
            }
            context.waitTicks(10);
            shot("quest_open");
            hover(284, 176);
            context.waitTicks(10);
            shot("corner_lifted");

            game.getServer().runCommand("give @a minecraft:oak_log 8");
            context.waitFor(minecraft -> ClientLibrary.progress(LOGS).complete());
            context.waitTicks(4);
            shot("tick_drawing");
            context.waitTicks(16);
            shot("quest_done");
            hover(144 + 24, 66);
            context.waitTicks(3);
            shot("envelope_hovered");
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(minecraft -> !ClientLibrary.progress(LOGS).claimed().isEmpty());
            context.waitTicks(3);
            shot("seal_breaking");
            context.waitTicks(12);
            check("the axe arrived", game.getServer().computeOnServer(server ->
                    server.getPlayerList().getPlayers().getFirst().getInventory().contains(stack -> stack.is(Items.STONE_AXE))));
            shot("claimed");

            hover(194, 109);
            context.waitTicks(3);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(15);
            shot("link_followed");
            input.pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(15);

            input.scroll(-1);
            input.scroll(1);
            context.waitTicks(15);
            hover(144 + 60, 39);
            context.waitTicks(3);
            shot("hand_in");
            game.getServer().runCommand("give @a minecraft:iron_ingot 3");
            context.waitTicks(25);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(minecraft -> ClientLibrary.progress(IRON).count("iron") == 3);
            check("hand in took the iron", game.getServer().computeOnServer(server ->
                    !server.getPlayerList().getPlayers().getFirst().getInventory().contains(stack -> stack.is(Items.IRON_INGOT))));

            hover(-8, 24);
            context.waitTicks(3);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(15);
            shot("index_with_progress");

            input.pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(15);
            Path pack = game.getServer().computeOnServer(server -> server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("edited"));
            writeEdit(pack);
            game.getServer().runCommand("reload");
            context.waitFor(minecraft -> ClientLibrary.library().chapters().get("fieldnotes:journal/first_steps").title().text().equals("Edited"));
            context.waitTicks(5);
            check("the broken file is reported", game.getServer().computeOnServer(server ->
                    BookFiles.loaded().problems().size() == 1 && BookFiles.loaded().problems().getFirst().contains("broken.json")));
            check("the book is still open", context.computeOnClient(minecraft -> minecraft.screen instanceof BookScreen));
            check("progress survived the reload", context.computeOnClient(minecraft -> ClientLibrary.progress(LOGS).complete()));
            shot("after_reload");
            context.setScreen(() -> null);
        }
    }

    static void hover(ClientGameTestContext context, int pageX, int pageY) {
        double[] at = context.computeOnClient(minecraft -> {
            Screen screen = minecraft.screen;
            double scale = minecraft.getWindow().getGuiScale();
            return new double[]{(screen.width / 2 - 144 + pageX + 0.5) * scale, ((screen.height - 184) / 2 + pageY + 0.5) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
    }

    private void hover(int pageX, int pageY) {
        hover(context, pageX, pageY);
    }

    private void shot(String name) {
        context.takeScreenshot(name);
    }

    static void check(String what, boolean passed) {
        if (!passed) {
            throw new AssertionError("Failed: " + what);
        }
    }

    static void writeEdit(Path pack) {
        try {
            Path chapter = pack.resolve("data/fieldnotes/marginalia/chapter/journal/first_steps.json");
            Files.createDirectories(chapter.getParent());
            Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"edit\",\"min_format\":[101,0],\"max_format\":[101,1]}}");
            Files.writeString(chapter.resolveSibling("broken.json"), "{\"schema_version\": 1, \"title\": ");
            Files.writeString(chapter, """
                    {"schema_version": 1, "title": "Edited", "icon": "minecraft:birch_sapling",
                     "quests": {"gather_logs": {"title": "Edited while open", "objectives": {"logs": {"type": "marginalia:item", "item": "#minecraft:logs", "count": 8}}}},
                     "spreads": [{"id": "the_forest", "left": [{"type": "heading", "text": "Edited"}], "right": [{"type": "quest", "quest": "gather_logs"}]}]}
                    """);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
