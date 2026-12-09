package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.NoteEditor;
import com.mervyn.marginalia.client.WebpTexture;
import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.PageTurner;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.item.ModItems;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Field;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;
import static com.mervyn.marginalia.gametest.BookScreenTest.hover;

public class NotesTest implements FabricClientGameTest {

    private static final String PINNED = "fieldnotes:journal/first_steps#the_forest/dark_oak";

    private static final Identifier HUT = Identifier.parse("fieldnotes:textures/journal/hut_sketch.webp");

    private ClientGameTestContext context;
    private TestInput input;
    private TestSingleplayerContext game;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        input = context.getInput();
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            this.game = game;
            game.getServer().runCommand("gamemode survival @a");
            game.getServer().runCommand("gamerule minecraft:immediate_respawn true");
            context.waitTicks(30);
            input.pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(3);
            input.pressKey(InputConstants.KEY_HOME);
            context.waitTicks(12);
            input.pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(12);
            shot("untouched");

            drag(260, 194, 90, 152, "note_carried");
            check("a new note opens for writing", editor().isOpen());
            input.typeChars("3 more on the hill behind the mill. The tall one has bees, leave it alone");
            context.waitTicks(3);
            shot("note_writing");
            hover(context, 131, 143);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            shot("note_pink");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            check("escape only puts the note down", !editor().isOpen() && context.computeOnClient(minecraft -> minecraft.screen instanceof BookScreen));
            check("the server has the words", saved().notes().size() == 1 && saved().notes().getFirst().text().startsWith("3 more"));
            check("and the colour", saved().notes().getFirst().colour().equals("pink"));

            Spot spot = saved().notes().getFirst().spot();
            drag(spot.x() + 20, spot.y() + 20, -5, 150, null);
            check("hung over the left edge", !saved().notes().getFirst().right() && saved().notes().getFirst().spot().x() == -Spot.OVERHANG);
            check("moving doesn't open it", !editor().isOpen());

            drag(144 + 120, 160, 144 + 60, 165, null);
            check("the pinned note slid", saved().moved().containsKey(PINNED));
            drag(144 + 60, 165, 400, 60, null);
            check("but can't be thrown away", saved().moved().get(PINNED) != null);
            shot("notes_stuck");
            drag(144 + 60, 165, 144 + 140, 150, null);

            hover(context, 170, 187);
            context.waitTicks(2);
            shot("ribbon_hovered");
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            check("the ribbon marks the page", saved().ribbons().get("red").spread().equals("the_forest"));

            input.pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(1);
            shot("notes_turning");
            context.waitTicks(12);
            shot("picture_note");
            check("the WebP picture is on the note", context.computeOnClient(minecraft ->
                    WebpTexture.isReady(HUT) && minecraft.getTextureManager().getTexture(HUT).getTexture().getWidth(0) == 108));
            input.pressKey(InputConstants.KEY_HOME);
            context.waitTicks(15);
            hover(context, 293, 122);
            context.waitTicks(2);
            shot("flags_from_index");
            hover(context, 170, 200);
            context.waitTicks(2);
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(12);
            check("the ribbon goes back to its page", turner().target() == 1);

            Annotations before = saved();
            context.setScreen(() -> null);
            game.getServer().runCommand("clear @a");
            context.waitFor(minecraft -> minecraft.player.getMainHandItem().isEmpty());
            game.getServer().runCommand("give @a marginalia:journal");
            context.waitFor(minecraft -> !minecraft.player.getMainHandItem().isEmpty());
            openBook();
            check("a new journal gets the lost notes back", saved().equals(before));
            context.setScreen(() -> null);

            game.getServer().runCommand("kill @a");
            context.waitTicks(40);
            check("the journal survived the death", saved().equals(before));

            game.getServer().runCommand("item replace entity @a hotbar.5 from entity @p hotbar.0");
            game.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:dirt");
            context.waitTicks(5);
            input.pressKey(InputConstants.KEY_K);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(5);
            input.pressKey(InputConstants.KEY_HOME);
            context.waitTicks(12);
            input.pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(12);
            Note note = saved().notes().getFirst();
            drag(note.spot().x() + 30, note.spot().y() + 20, -40, 100, "note_thrown");
            check("your own note comes off", saved().notes().isEmpty());
            context.setScreen(() -> null);
        }
    }

    private void openBook() {
        input.pressKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.waitTicks(5);
    }

    private void drag(int fromX, int fromY, int toX, int toY, String name) {
        hover(context, fromX, fromY);
        input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
        hover(context, (fromX + toX) / 2, (fromY + toY) / 2);
        context.waitTicks(1);
        hover(context, toX, toY);
        context.waitTicks(2);
        if (name != null) {
            shot(name);
        }
        input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    private void shot(String name) {
        context.takeScreenshot("notes_" + name);
    }

    private Annotations saved() {
        return game.getServer().computeOnServer(server -> {
            var inventory = server.getPlayerList().getPlayers().getFirst().getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.is(ModItems.JOURNAL.get())) {
                    return JournalItem.annotations(stack);
                }
            }
            throw new AssertionError("There is no journal in the inventory");
        });
    }

    private NoteEditor editor() {
        return (NoteEditor) get("editor");
    }

    private PageTurner turner() {
        return (PageTurner) get("turner");
    }

    private Object get(String name) {
        return context.computeOnClient(minecraft -> {
            try {
                Field field = BookScreen.class.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(minecraft.screen);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        });
    }
}
