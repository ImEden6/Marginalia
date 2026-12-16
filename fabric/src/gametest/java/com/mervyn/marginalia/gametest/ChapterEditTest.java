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
import com.mervyn.marginalia.editor.Field;
import com.mervyn.marginalia.editor.Settings;
import com.mervyn.marginalia.item.JournalItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.DyeColor;

import java.util.List;
import java.util.function.Predicate;

public class ChapterEditTest implements FabricClientGameTest {

    private static final String BOOK = "fieldnotes:journal";
    private static final String NEW_CHAPTER = "fieldnotes:journal/the_far_north";
    private static final String NEW_BOOK = "mypack:guide";
    private static final int SLIP_X = Page.WIDTH + BookScreen.COVER_WIDTH / 2 + 4;
    private static final int TABS_X = 2 * Page.WIDTH + 5;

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
        int dye = DyeColor.LIGHT_BLUE.ordinal();
        clickSlip(fields, 0, EditForm.MARGIN + dye % EditForm.DYES_IN_A_ROW * EditForm.DYE_SPACING + 5,
                rowBottom(fields, "tab_colour", 0) - rowHeight(field(fields, "tab_colour"), 0) + TextBlock.LINE_HEIGHT + dye / EditForm.DYES_IN_A_ROW * EditForm.DYE_SPACING + 5);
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
        save("new_book_edited", library -> library.books().get(NEW_BOOK).title().equals(new Line("Pack guide", false)));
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

    private static int rowBottom(List<Field> fields, String name, int chapters) {
        return EditForm.MARGIN + TextBlock.LINE_HEIGHT + fields.subList(0, fields.indexOf(field(fields, name)) + 1).stream()
                .mapToInt(field -> EditForm.ROW_GAP + rowHeight(field, chapters)).sum();
    }

    private static int rowHeight(Field field, int chapters) {
        return switch (field.input()) {
            case TICK -> TextBlock.LINE_HEIGHT + 1;
            case CHAPTERS -> TextBlock.LINE_HEIGHT + chapters * EditForm.ENTRY_HEIGHT;
            case DYE -> TextBlock.LINE_HEIGHT + 2 * EditForm.DYE_SPACING;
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
