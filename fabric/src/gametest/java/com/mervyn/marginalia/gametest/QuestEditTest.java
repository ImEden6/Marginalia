package com.mervyn.marginalia.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.client.EditForm;
import com.mervyn.marginalia.client.EditScreen;
import com.mervyn.marginalia.client.Page;
import com.mervyn.marginalia.client.TextBlock;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Widget;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.editor.Entry;
import com.mervyn.marginalia.editor.Field;
import com.mervyn.marginalia.editor.Piece;
import com.mervyn.marginalia.quest.CheckmarkObjective;
import com.mervyn.marginalia.quest.ExperienceReward;
import com.mervyn.marginalia.quest.ItemObjective;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

import java.util.List;
import java.util.Optional;

public class QuestEditTest implements FabricClientGameTest {

    private static final String CHAPTER = "fieldnotes:journal/out_and_about";
    private static final String EARLIER_QUEST = "stretch";
    private static final String NEW_NAME = "feed_goats";

    private static final int ADD_PAGE = 2;
    private static final int TRAY_X = -46;
    private static final int SLIP_X = Page.WIDTH + BookScreen.COVER_WIDTH / 2 + 4;

    private ClientGameTestContext context;
    private TestInput input;
    private String name;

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
            openEditor();
            newQuest();
            addObjective();
            addReward();
            raiseObjective();
            requireQuest();
            rename();
            copyAndDelete();
            context.setScreen(() -> null);
        }
    }

    private void openEditor() {
        input.pressKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.waitTicks(5);
        input.pressKey(InputConstants.KEY_HOME);
        context.waitTicks(15);
        click(2 * Page.WIDTH + 5, 24 + 2 * 21 + 8);
        context.waitTicks(25);
        click(2 * Page.WIDTH - 44, -7);
        context.waitForScreen(EditScreen.class);
        context.waitTicks(20);
    }

    private void newQuest() {
        int quests = chapter().quests().size();
        click(Page.WIDTH + (ADD_PAGE - 3) * 22 + 11, Page.HEIGHT / 2 + 120 + 4 + 11);
        dragFromTray(Piece.QUEST, Page.WIDTH / 2, Page.HEIGHT / 4);
        context.takeScreenshot("quest_dropped");
        input.typeChars("Feed the goats");
        save("quest_new");
        name = shownQuests().getFirst();
        check("there is one more quest", chapter().quests().size() == quests + 1);
        check("the quest has its title", quest().title().equals(new Line("Feed the goats", false)));
        check("the quest starts with one thing to tick off", quest().objectives().size() == 1 && quest().objectives().values().iterator().next() instanceof CheckmarkObjective);
    }

    private void addObjective() {
        clickAdd(Entry.BRING);
        context.takeScreenshot("quest_objective_opened");
        input.typeChars("minecraft:whea");
        context.waitTicks(3);
        context.takeScreenshot("quest_objective_hints");
        input.typeChars("t");
        input.pressKey(InputConstants.KEY_TAB);
        input.typeChars("12");
        context.waitTicks(3);
        context.takeScreenshot("quest_objective_typed");
        stopTyping();
        backToQuest();
        context.takeScreenshot("quest_objective_listed");
        save("quest_objective_saved");
        ItemObjective wheat = new ItemObjective(new ExtraCodecs.TagOrElementLocation(Identifier.withDefaultNamespace("wheat"), false), 12, false, Optional.empty());
        check("the quest asks for 12 wheat", wheat.equals(quest().objectives().get(objectives().getLast())));
        check("the new objective is second", objectives().size() == 2);
    }

    private void addReward() {
        clickAdd(Entry.EXPERIENCE);
        input.typeChars("25");
        input.pressKey(InputConstants.KEY_TAB);
        input.typeChars("2");
        context.waitTicks(3);
        context.takeScreenshot("quest_reward_typed");
        stopTyping();
        backToQuest();
        save("quest_reward_saved");
        check("the quest gives experience", quest().rewards().size() == 1 && quest().rewards().containsValue(new ExperienceReward(25, 2)));
    }

    private void raiseObjective() {
        List<String> before = objectives();
        clickEntry(Entry.OBJECTIVES, 1);
        context.takeScreenshot("quest_objective_reopened");
        clickRaise(Entry.BRING);
        context.takeScreenshot("quest_objective_raised");
        backToQuest();
        save("quest_order_saved");
        check("the wheat comes first", objectives().equals(before.reversed()));
    }

    private void requireQuest() {
        clickWritten("requires");
        input.typeChars("stre");
        context.waitTicks(3);
        context.takeScreenshot("quest_requires_hints");
        input.typeChars("tch");
        stopTyping();
        save("quest_requires_saved");
        check("the quest needs the other one first", quest().requires().equals(List.of(EARLIER_QUEST)));
    }

    private void rename() {
        Quest before = quest();
        String oldName = name;
        clickWritten("name");
        shortcut(InputConstants.KEY_A);
        input.typeChars(NEW_NAME);
        context.waitTicks(3);
        context.takeScreenshot("quest_name_typed");
        save("quest_renamed");
        name = NEW_NAME;
        check("the old name is gone", !chapter().quests().containsKey(oldName));
        check("only the name changed", before.equals(quest()));
        check("the page shows the renamed quest", shownQuests().equals(List.of(NEW_NAME)));
    }

    private void copyAndDelete() {
        shortcut(InputConstants.KEY_C);
        shortcut(InputConstants.KEY_V);
        save("quest_copied");
        String copy = shownQuests().getLast();
        check("the copy has its own name", shownQuests().size() == 2 && !copy.equals(NEW_NAME));
        check("the copy is the same quest", quest().equals(chapter().quests().get(copy)));
        input.pressKey(InputConstants.KEY_DELETE);
        save("quest_copy_deleted");
        check("the copy is gone", !chapter().quests().containsKey(copy));
        check("the first quest is still there", chapter().quests().containsKey(NEW_NAME) && shownQuests().equals(List.of(NEW_NAME)));
    }

    private Chapter chapter() {
        return context.computeOnClient(minecraft -> ClientLibrary.library().chapters().get(CHAPTER));
    }

    private Quest quest() {
        return chapter().quests().get(name);
    }

    private List<String> objectives() {
        return List.copyOf(quest().objectives().keySet());
    }

    private List<String> shownQuests() {
        Spread added = chapter().spreads().stream().filter(spread -> spread.id().startsWith("page_")).findFirst().orElseThrow();
        return added.left().stream().map(widget -> ((Widget.QuestEntry) widget).quest()).toList();
    }

    private void clickAdd(Entry entry) {
        String list = entry.lists().getFirst();
        List<Entry> kinds = Entry.in(list);
        int fromRight = Math.min(kinds.size(), EditForm.KINDS_IN_A_ROW) - kinds.indexOf(entry) % EditForm.KINDS_IN_A_ROW;
        int fromBottom = kindRows(list) - kinds.indexOf(entry) / EditForm.KINDS_IN_A_ROW;
        clickSlip(questFields(), EditForm.WIDTH - EditForm.MARGIN - fromRight * EditForm.ENTRY_HEIGHT + EditForm.ICON / 2,
                rowBottom(list) - fromBottom * EditForm.ENTRY_HEIGHT + EditForm.ENTRY_HEIGHT / 2);
    }

    private void clickEntry(String list, int index) {
        Field field = questField(list);
        int firstEntry = rowBottom(list) - rowHeight(field) + TextBlock.LINE_HEIGHT;
        clickSlip(questFields(), EditForm.WIDTH / 2, firstEntry + index * EditForm.ENTRY_HEIGHT + EditForm.ENTRY_HEIGHT / 2);
    }

    private void clickWritten(String field) {
        clickSlip(questFields(), EditForm.WIDTH / 2, rowBottom(field) - TextBlock.LINE_HEIGHT / 2);
    }

    private void clickRaise(Entry entry) {
        clickSlip(entry.fields(), EditForm.WIDTH - EditForm.EDGE - 2 * EditForm.ICON + EditForm.ICON / 2, EditForm.TITLE_BUTTON_Y + EditForm.ICON / 2);
    }

    private void clickSlip(List<Field> fields, int x, int y) {
        click(SLIP_X + x, (Page.HEIGHT - slipHeight(fields)) / 2 + y);
    }

    private List<Field> questFields() {
        JsonObject quest = JsonParser.parseString(context.computeOnClient(minecraft -> ClientLibrary.source(FileKind.CHAPTER, CHAPTER))).getAsJsonObject()
                .getAsJsonObject("quests").getAsJsonObject(name);
        return Piece.QUEST.fields().stream().filter(field -> field.applies(quest)).toList();
    }

    private static int kindRows(String list) {
        return Math.ceilDiv(Entry.in(list).size(), EditForm.KINDS_IN_A_ROW);
    }

    private static Field questField(String name) {
        return Piece.QUEST.fields().stream().filter(field -> field.name().equals(name)).findFirst().orElseThrow();
    }

    private int rowBottom(String name) {
        List<Field> fields = questFields();
        return rowsBottom(fields.subList(0, fields.indexOf(questField(name)) + 1));
    }

    private int slipHeight(List<Field> fields) {
        return rowsBottom(fields) + EditForm.MARGIN;
    }

    private int rowsBottom(List<Field> fields) {
        return EditForm.MARGIN + TextBlock.LINE_HEIGHT + fields.stream().mapToInt(field -> EditForm.ROW_GAP + rowHeight(field)).sum();
    }

    private int rowHeight(Field field) {
        return switch (field.input()) {
            case TICK, STACKED, NUMBER -> TextBlock.LINE_HEIGHT + 1;
            case ENTRIES -> TextBlock.LINE_HEIGHT + (entries(field.name()) + kindRows(field.name())) * EditForm.ENTRY_HEIGHT;
            default -> 2 * TextBlock.LINE_HEIGHT;
        };
    }

    private int entries(String list) {
        return list.equals(Entry.OBJECTIVES) ? quest().objectives().size() : quest().rewards().size();
    }

    private void stopTyping() {
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
    }

    private void backToQuest() {
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
    }

    private void save(String shot) {
        context.waitTicks(3);
        String before = context.computeOnClient(minecraft -> ClientLibrary.source(FileKind.CHAPTER, CHAPTER));
        shortcut(InputConstants.KEY_S);
        context.waitFor(minecraft -> !ClientLibrary.source(FileKind.CHAPTER, CHAPTER).equals(before));
        context.waitTicks(5);
        context.takeScreenshot(shot);
    }

    private void shortcut(int key) {
        context.runOnClient(minecraft -> minecraft.screen.keyPressed(new KeyEvent(key, 0, InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER)));
        context.waitTicks(2);
    }

    private void dragFromTray(Piece piece, int toX, int toY) {
        hover(TRAY_X, Page.HEIGHT / 2 - Piece.values().length * 11 + piece.ordinal() * 22 + 11);
        input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        hover(toX / 2, toY);
        context.waitTicks(1);
        hover(toX, toY);
        context.waitTicks(2);
        context.takeScreenshot("quest_dragged");
        input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void click(int x, int y) {
        hover(x, y);
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private void hover(int x, int y) {
        BookScreenTest.hover(context, x, y);
    }

    private static void check(String what, boolean holds) {
        BookScreenTest.check(what, holds);
    }
}
