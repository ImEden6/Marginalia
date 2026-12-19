package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.client.EditForm;
import com.mervyn.marginalia.client.EditScreen;
import com.mervyn.marginalia.client.Page;
import com.mervyn.marginalia.client.TextBlock;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Patch;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.editor.Field;
import com.mervyn.marginalia.editor.Settings;
import com.mervyn.marginalia.item.JournalItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class ChapterEditTest implements FabricClientGameTest {

    private static final String BOOK = "fieldnotes:journal";
    private static final String NEW_CHAPTER = "fieldnotes:journal/the_far_north";
    private static final String NEW_BOOK = "mypack:guide";
    private static final int SLIP_X = Page.WIDTH + BookScreen.COVER_WIDTH / 2 + 4;
    private static final int TABS_X = 2 * Page.WIDTH + 5;

    private ClientGameTestContext context;
    private TestInput input;
    private boolean patched;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        input = context.getInput();
        context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
        input.resizeWindow(1280, 720);
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(world -> world.setAllowCommands(true)).create()) {
            game.getServer().runCommand("gamemode creative @a");
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"" + BOOK + "\"]");
            context.waitFor(minecraft -> !minecraft.player.getMainHandItem().isEmpty() && minecraft.player.canUseGameMasterBlocks());
            openEditor();
            newChapter();
            bookSettings();
            takeOffAndPutBack();
            context.setScreen(() -> null);
            newBook(game);
            context.setScreen(() -> null);
        }
    }

    private void openEditor() {
        input.pressKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.waitTicks(5);
        input.pressKey(InputConstants.KEY_HOME);
        context.waitTicks(20);
        click(2 * Page.WIDTH - 44, -7);
        context.waitForScreen(EditScreen.class);
        context.waitTicks(10);
        context.takeScreenshot("chapter_editor_from_index");
    }

    private void newChapter() {
        click(TABS_X, 24 + 2 * 21 + 17 + 4 + 8);
        input.typeChars("The far north!");
        input.pressKey(InputConstants.KEY_TAB);
        input.typeChars("minecraft:snowb");
        context.waitTicks(3);
        context.takeScreenshot("chapter_icon_hints");
        input.typeChars("all");
        stopTyping();
        List<Field> fields = Settings.CHAPTER;
        clickDye(fields, "tab_colour", 0, DyeColor.LIGHT_BLUE);
        context.takeScreenshot("chapter_slip");
        save("chapter_saved", library -> library.chapters().containsKey(NEW_CHAPTER) && library.books().get(BOOK).chapters().contains(NEW_CHAPTER));
        Chapter chapter = context.computeOnClient(minecraft -> ClientLibrary.library().chapters().get(NEW_CHAPTER));
        check("the chapter has its title", chapter.title().equals(new Line("The far north!", false)));
        check("the chapter has its icon", chapter.icon().equals("minecraft:snowball"));
        check("the tab is light blue", chapter.tabColour().equals("light_blue"));
        check("the chapter is last in the book", book().chapters().size() == 4 && book().chapters().getLast().equals(NEW_CHAPTER));
    }

    private void bookSettings() {
        click(-6, 24);
        context.takeScreenshot("book_slip");
        List<Field> fields = Settings.BOOK;
        clickSlip(fields, 4, EditForm.MARGIN + 5, rowBottom(fields, "progress", 4) - 5);
        clickChapter(3, 4);
        context.takeScreenshot("chapter_slip_from_book");
        clickRaise();
        context.takeScreenshot("chapter_raised");
        save("book_saved", library -> library.books().get(BOOK).chapters().get(2).equals(NEW_CHAPTER));
        check("progress is no longer shared", !book().teamProgress() && book().keepOnDeath() && book().quickOpen());
    }

    private void takeOffAndPutBack() {
        input.pressKey(InputConstants.KEY_DELETE);
        context.waitTicks(3);
        context.takeScreenshot("chapter_taken_off");
        shortcut(InputConstants.KEY_Z);
        shortcut(InputConstants.KEY_Y);
        save("chapter_taken_off_saved", library -> library.books().get(BOOK).chapters().size() == 3);
        check("the file stays", context.computeOnClient(minecraft -> ClientLibrary.library().chapters().containsKey(NEW_CHAPTER)));
        clickSlip(Settings.BOOK, 3, EditForm.WIDTH / 2, rowBottom(Settings.BOOK, "chapter", 3) - 5);
        input.typeChars("north");
        context.waitTicks(3);
        context.takeScreenshot("chapter_from_elsewhere");
        clickSlip(Settings.BOOK, 3, EditForm.WIDTH / 2, rowBottom(Settings.BOOK, "chapter", 3) + 1 + 5 + 4);
        save("chapter_put_back", library -> library.books().get(BOOK).chapters().size() == 4);
        shortcut(InputConstants.KEY_Z);
        save("chapter_undone", library -> library.books().get(BOOK).chapters().size() == 3);
    }

    private void newBook(TestSingleplayerContext game) {
        game.getServer().runCommand("clear @a");
        game.getServer().runCommand("execute as @p run marginalia create " + NEW_BOOK);
        context.waitFor(minecraft -> NEW_BOOK.equals(JournalItem.book(minecraft.player.getMainHandItem(), ClientLibrary.library()))
                && ClientLibrary.library().books().containsKey(NEW_BOOK), 200);
        input.pressKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.waitTicks(20);
        context.takeScreenshot("new_book");
        Book made = context.computeOnClient(minecraft -> ClientLibrary.library().books().get(NEW_BOOK));
        check("the new book is called Guide", made.title().equals(new Line("Guide", false)));
        click(2 * Page.WIDTH - 44, -7);
        context.waitForScreen(EditScreen.class);
        context.waitTicks(5);
        click(-6, 24);
        clickSlip(Settings.BOOK, 1, EditForm.WIDTH / 2, rowBottom(Settings.BOOK, "title", 1) - 5);
        shortcut(InputConstants.KEY_A);
        input.typeChars("Pack guide");
        clickSlip(Settings.BOOK, 1, EditForm.WIDTH / 2, rowBottom(Settings.BOOK, "patch", 1) - 5);
        input.typeChars("minecraft:iron_pickaxe");
        stopTyping();
        patched = true;
        clickDye(Settings.BOOK, "cover_colour", 1, DyeColor.BLUE);
        context.takeScreenshot("cover_not_saved_yet");
        dragOnCover(5, 18, 17, 6);
        dragOnCover(20, 11, 18, 9);
        context.takeScreenshot("patch_moved");
        shortcut(InputConstants.KEY_Z);
        clickSlip(Settings.BOOK, 1, EditForm.MARGIN + 5, rowBottom(Settings.BOOK, "patch_at", 1) - EditForm.COVER_HEIGHT - 5);
        context.takeScreenshot("patch_resize_undone");
        shortcut(InputConstants.KEY_Y);
        save("new_book_edited", library -> library.books().get(NEW_BOOK).title().equals(new Line("Pack guide", false)));
        made = context.computeOnClient(minecraft -> ClientLibrary.library().books().get(NEW_BOOK));
        check("the cover is blue with a pickaxe on it", made.coverColour().equals("blue") && made.patch().equals(new Patch("minecraft:iron_pickaxe", new Spot(10, 1), 8)));
        context.setScreen(() -> null);
        covers(game);
    }

    private void covers(TestSingleplayerContext game) {
        Map<String, String> looks = Map.of(
                "chest", "\"cover_colour\": \"red\", \"patch\": \"minecraft:chest\"",
                "compass", "\"cover_colour\": \"yellow\", \"patch\": \"minecraft:compass\", \"patch_at\": [0, 0], \"patch_size\": 6",
                "shiny", "\"cover_colour\": \"purple\", \"patch\": \"minecraft:enchanted_golden_apple\"",
                "plain", "\"patch\": \"minecraft:bread\", \"patch_at\": [4, 14], \"patch_size\": 16",
                "dyed", "\"cover_colour\": \"white\"",
                "itself", "\"cover_colour\": \"black\", \"patch\": \"marginalia:journal\"");
        game.getServer().runOnServer(server -> {
            Path packs = server.getWorldPath(LevelResource.DATAPACK_DIR);
            try (Stream<Path> files = Files.walk(packs)) {
                Path folder = files.filter(file -> file.endsWith("mypack/marginalia/book")).findFirst().orElseThrow();
                for (Map.Entry<String, String> look : looks.entrySet()) {
                    Files.writeString(folder.resolve(look.getKey() + ".json"),
                            "{\"schema_version\": 1, \"title\": \"A\", \"chapters\": [\"" + BOOK + "/underground\"], " + look.getValue() + "}");
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        game.getServer().runCommand("reload");
        context.waitFor(minecraft -> ClientLibrary.library().books().containsKey("mypack:itself"), 200);
        for (String look : looks.keySet().stream().sorted().toList()) {
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"mypack:" + look + "\"]");
        }
        game.getServer().runCommand("fill -4 -60 6 4 -57 6 smooth_stone");
        String[] framed = {"guide", "plain", "compass", "shiny"};
        for (int i = 0; i < framed.length; i++) {
            String place = (2 - i) + " -58 5";
            game.getServer().runCommand("summon item_frame " + place + " {block_pos:[I;" + place.replace(' ', ',') + "],Facing:2b,Item:{id:\"marginalia:journal\",components:{\"marginalia:book_id\":\"mypack:"
                    + framed[i] + "\",\"marginalia:wear\":" + i * 33 + "}}}");
        }
        game.getServer().runCommand("time set noon");
        game.getServer().runCommand("tp @a 0.5 -60 2 0 -16");
        context.waitTicks(20);
        context.takeScreenshot("covers_framed");
        game.getServer().runCommand("tp @a 0.5 -60 -8.5 0 0");
        context.waitTicks(10);
        context.takeScreenshot("covers_in_hand");
        context.runOnClient(minecraft -> minecraft.options.guiScale().set(4));
        context.runOnClient(minecraft -> minecraft.setScreen(new InventoryScreen(minecraft.player)));
        context.waitTicks(10);
        context.takeScreenshot("covers_in_inventory");
        context.setScreen(() -> null);
        context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
        input.pressKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.waitTicks(20);
        context.takeScreenshot("cover_blue_open");
        context.setScreen(() -> null);
    }

    private void dragOnCover(int fromX, int fromY, int toX, int toY) {
        int left = EditForm.COVER_LEFT;
        int top = rowBottom(Settings.BOOK, "patch_at", 1) - EditForm.COVER_HEIGHT;
        int height = rowBottom(Settings.BOOK, Settings.BOOK.getLast().name(), 1) + EditForm.MARGIN;
        int slipY = (Page.HEIGHT - height) / 2 + top;
        BookScreenTest.hover(context, SLIP_X + left + fromX * EditForm.COVER_SCALE, slipY + fromY * EditForm.COVER_SCALE);
        context.waitTicks(2);
        input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        BookScreenTest.hover(context, SLIP_X + left + toX * EditForm.COVER_SCALE, slipY + toY * EditForm.COVER_SCALE);
        context.waitTicks(2);
        input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void clickDye(List<Field> fields, String name, int chapters, DyeColor dye) {
        clickSlip(fields, chapters, EditForm.MARGIN + dye.ordinal() % EditForm.DYES_IN_A_ROW * EditForm.DYE_SPACING + 5,
                rowBottom(fields, name, chapters) - rowHeight(field(fields, name), chapters) + TextBlock.LINE_HEIGHT + dye.ordinal() / EditForm.DYES_IN_A_ROW * EditForm.DYE_SPACING + 5);
    }

    private Book book() {
        return context.computeOnClient(minecraft -> ClientLibrary.library().books().get(BOOK));
    }

    private void clickChapter(int index, int chapters) {
        clickSlip(Settings.BOOK, chapters, EditForm.WIDTH / 2, rowBottom(Settings.BOOK, "chapters", chapters) - (chapters - index) * EditForm.ENTRY_HEIGHT + 8);
    }

    private void clickRaise() {
        clickSlip(Settings.CHAPTER, 0, EditForm.WIDTH - EditForm.EDGE - 2 * EditForm.ICON + EditForm.ICON / 2, EditForm.TITLE_BUTTON_Y + EditForm.ICON / 2);
    }

    private void clickSlip(List<Field> fields, int chapters, int x, int y) {
        int height = rowBottom(fields, fields.getLast().name(), chapters) + EditForm.MARGIN;
        click(SLIP_X + x, (Page.HEIGHT - height) / 2 + y);
    }

    private static Field field(List<Field> fields, String name) {
        return fields.stream().filter(field -> field.name().equals(name)).findFirst().orElseThrow();
    }

    private int rowBottom(List<Field> fields, String name, int chapters) {
        return EditForm.MARGIN + TextBlock.LINE_HEIGHT + fields.subList(0, fields.indexOf(field(fields, name)) + 1).stream()
                .mapToInt(field -> EditForm.ROW_GAP + rowHeight(field, chapters)).sum();
    }

    private int rowHeight(Field field, int chapters) {
        return switch (field.input()) {
            case TICK -> TextBlock.LINE_HEIGHT + 1;
            case CHAPTERS -> TextBlock.LINE_HEIGHT + chapters * EditForm.ENTRY_HEIGHT;
            case DYE -> TextBlock.LINE_HEIGHT + 2 * EditForm.DYE_SPACING;
            case PATCH_PLACE -> patched ? TextBlock.LINE_HEIGHT + EditForm.COVER_HEIGHT : -EditForm.ROW_GAP;
            default -> 2 * TextBlock.LINE_HEIGHT;
        };
    }

    private void stopTyping() {
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
    }

    private void save(String shot, Predicate<Library> done) {
        context.waitTicks(3);
        shortcut(InputConstants.KEY_S);
        context.waitFor(minecraft -> done.test(ClientLibrary.library()), 200);
        context.waitTicks(5);
        context.takeScreenshot(shot);
    }

    private void shortcut(int key) {
        context.runOnClient(minecraft -> minecraft.screen.keyPressed(new KeyEvent(key, 0, InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER)));
        context.waitTicks(2);
    }

    private void click(int x, int y) {
        BookScreenTest.hover(context, x, y);
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static void check(String what, boolean holds) {
        BookScreenTest.check(what, holds);
    }
}
