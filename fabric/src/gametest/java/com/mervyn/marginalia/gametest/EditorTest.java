package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.client.EditScreen;
import com.mervyn.marginalia.client.Page;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Widget;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.editor.Piece;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;

public class EditorTest implements FabricClientGameTest {

    private static final String CHAPTER = "fieldnotes:journal/out_and_about";
    private static final int ADD_PAGE = 2;
    private static final int REMOVE_PAGE = 3;
    private static final int TRAY_X = -46;
    private static final int GOAT_X = 72;
    private static final int GOAT_Y = 110;

    private ClientGameTestContext context;
    private TestInput input;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        input = context.getInput();
        context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
        input.resizeWindow(1280, 720);
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(world -> world.setAllowCommands(true)).create()) {
            game.getServer().runCommand("gamemode creative @a");
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"fieldnotes:journal\"]");
            context.waitFor(minecraft -> !minecraft.player.getMainHandItem().isEmpty() && minecraft.player.canUseGameMasterBlocks());
            input.pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(5);
            input.pressKey(InputConstants.KEY_HOME);
            context.waitTicks(15);
            hover(2 * Page.WIDTH + 5, 24 + 2 * 21 + 8);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(25);
            input.pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(20);
            context.takeScreenshot("edit_pencil");
            hover(2 * Page.WIDTH - 44, -7);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(EditScreen.class);
            context.waitTicks(20);
            context.takeScreenshot("edit_open");

            hover(GOAT_X, GOAT_Y);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            context.takeScreenshot("edit_goat");
            drag(GOAT_X, GOAT_Y, GOAT_X, GOAT_Y + 16, "edit_goat_dragged");
            drag(TRAY_X, tray(Piece.TEXT.ordinal()), GOAT_X, 36, "edit_text_dragged");
            input.typeChars("Hello goats");
            context.waitTicks(3);
            context.takeScreenshot("edit_text_typed");
            save();
            Spread ledge = ledge();
            check("the new text is where it was dropped", ledge.left().get(1).equals(new Widget.Text(new Line("Hello goats", false))));
            check("the goat came loose", ledge.left().get(3) instanceof Widget.Sketch goat && goat.at().isPresent());
            Path file = game.getServer().computeOnServer(server -> server.getWorldPath(LevelResource.DATAPACK_DIR))
                    .resolve("marginalia_edits/data/fieldnotes/marginalia/chapter/journal/out_and_about.json");
            check("the file has the change", read(file).contains("{ \"type\": \"text\", \"text\": \"Hello goats\" }"));

            drag(GOAT_X, GOAT_Y + 16, Page.WIDTH + GOAT_X, 30, "edit_goat_crosses");
            save();
            check("the goat moved to the other page", ledge().left().size() == 3 && ledge().right().getLast() instanceof Widget.Sketch);

            shortcut(InputConstants.KEY_Z);
            save();
            check("undo reaches past a save", ledge().equals(ledge));
            tryEveryPiece();
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(5);
            context.takeScreenshot("edit_back_in_the_book");
            input.resizeWindow(854, 480);
            context.waitTicks(5);
            hover(2 * Page.WIDTH - 44, -7);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(EditScreen.class);
            context.waitTicks(3);
            hover(GOAT_X, GOAT_Y);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            context.takeScreenshot("edit_small_window");
            context.setScreen(() -> null);

            game.getServer().runCommand("gamemode survival @a");
            context.waitFor(minecraft -> !minecraft.player.canUseGameMasterBlocks());
        }
    }

    private void tryEveryPiece() {
        int spreads = spreads().size();
        tool(ADD_PAGE);
        drag(TRAY_X, tray(Piece.HEADING.ordinal()), 72, 30, "piece_heading_dragged");
        input.typeChars("Everything");
        input.pressKey(InputConstants.KEY_ESCAPE);
        drag(TRAY_X, tray(Piece.IMAGE.ordinal()), 72, 90, "piece_image_dragged");
        context.takeScreenshot("piece_image");
        input.typeChars("goat");
        context.waitTicks(3);
        context.takeScreenshot("piece_image_no_match");
        input.pressKey(InputConstants.KEY_ESCAPE);
        drag(111, 127, 127, 143, "piece_image_resized");
        drag(TRAY_X, tray(Piece.ITEM.ordinal()), Page.WIDTH + 40, 40, "piece_item_dragged");
        input.typeChars("minecraft:clo");
        context.waitTicks(3);
        context.takeScreenshot("piece_item_hints");
        input.typeChars("ck");
        input.pressKey(InputConstants.KEY_TAB);
        input.typeChars("Tick tock");
        input.pressKey(InputConstants.KEY_RETURN);
        drag(TRAY_X, tray(Piece.ENTITY.ordinal()), Page.WIDTH + 100, 70, "piece_entity_dragged");
        hover(324, 149);
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        context.takeScreenshot("piece_entity_not_taped");
        input.pressKey(InputConstants.KEY_ESCAPE);
        drag(TRAY_X, tray(Piece.NOTE.ordinal()), Page.WIDTH + 60, 140, "piece_note_dragged");
        context.takeScreenshot("piece_note");
        input.pressKey(InputConstants.KEY_ESCAPE);
        input.pressKey(InputConstants.KEY_RIGHT);
        context.waitTicks(3);
        save();
        check("a spread was added", spreads().size() == spreads + 1);
        Spread added = spreads().stream().filter(spread -> spread.id().startsWith("page_")).findFirst().orElseThrow();
        check("the left page has a heading and a picture", added.left().size() == 2 && added.left().get(1) instanceof Widget.Image image && image.width() == image.height() && image.width() > 64);
        check("the right page has an item, a mob and a note", added.right().size() == 3 && added.right().get(2) instanceof Widget.Note);
        check("the mob lost its tape", added.right().get(1).toString().contains("taped=false"));
        check("the item kept its caption", added.right().getFirst().toString().contains("Tick tock") && added.right().getFirst().toString().contains("minecraft:clock"));

        drag(Page.WIDTH + 100, 70, Page.WIDTH + 100, -60, "piece_thrown_away");
        shortcut(InputConstants.KEY_S);
        context.waitTicks(20);
        check("throwing a piece off the book removes it", spreads().stream().filter(spread -> spread.id().equals(added.id())).findFirst().orElseThrow().right().size() == 2);
        tool(REMOVE_PAGE);
        shortcut(InputConstants.KEY_S);
        context.waitTicks(20);
        check("the spread was torn out", spreads().size() == spreads);
    }

    private void tool(int index) {
        hover(Page.WIDTH + (index - 3) * 22 + 11, Page.HEIGHT / 2 + 120 + 4 + 11);
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private List<Spread> spreads() {
        return context.computeOnClient(minecraft -> ClientLibrary.library().chapters().get(CHAPTER).spreads());
    }

    private Spread ledge() {
        return spreads().stream().filter(spread -> spread.id().equals("the_ledge")).findFirst().orElseThrow();
    }

    private void save() {
        String before = source();
        shortcut(InputConstants.KEY_S);
        waitFor(minecraft -> !ClientLibrary.source(FileKind.CHAPTER, CHAPTER).equals(before));
        context.waitTicks(5);
        context.takeScreenshot("edit_saved");
    }

    private String source() {
        return context.computeOnClient(minecraft -> ClientLibrary.source(FileKind.CHAPTER, CHAPTER));
    }

    private void waitFor(Predicate<Minecraft> done) {
        context.waitFor(done::test);
    }

    private void shortcut(int key) {
        context.runOnClient(minecraft -> minecraft.screen.keyPressed(new KeyEvent(key, 0, InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER)));
        context.waitTicks(2);
    }

    private static int tray(int index) {
        return Page.HEIGHT / 2 - Piece.values().length * 11 + index * 22 + 11;
    }

    private void drag(int fromX, int fromY, int toX, int toY, String shot) {
        hover(fromX, fromY);
        input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        hover((fromX + toX) / 2, (fromY + toY) / 2);
        context.waitTicks(1);
        hover(toX, toY);
        context.waitTicks(2);
        context.takeScreenshot(shot);
        input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void hover(int x, int y) {
        BookScreenTest.hover(context, x, y);
    }

    private static void check(String what, boolean holds) {
        BookScreenTest.check(what, holds);
    }
}
