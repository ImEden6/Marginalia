package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.recipe.RecipeViewer;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;
import static com.mervyn.marginalia.gametest.BookScreenTest.hover;

public class SketchTest implements FabricClientGameTest {

    private static final String IRON = "fieldnotes:journal/underground#iron_toll";

    private ClientGameTestContext context;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        context.runOnClient(minecraft -> minecraft.options.guiScale().set(3));
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            game.getServer().runCommand("gamemode survival @a");
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"fieldnotes:journal\"]");
            context.waitTicks(20);
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.getInput().pressKey(InputConstants.KEY_HOME);
            for (int i = 0; i < 3; i++) {
                context.waitTicks(15);
                context.getInput().pressKey(InputConstants.KEY_RIGHT);
            }
            context.waitTicks(20);
            context.takeScreenshot("sketch_pencil");
            game.getServer().runCommand("give @a minecraft:iron_ingot 2");
            context.waitTicks(10);
            hover(context, 204, 39);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitFor(minecraft -> ClientLibrary.progress(IRON).count("iron") == 2);
            context.waitTicks(25);
            context.takeScreenshot("sketch_half_coloured");

            hover(context, 72, 128);
            context.waitTicks(3);
            context.takeScreenshot("sketch_hovered");
            lookUp(InputConstants.MOUSE_BUTTON_LEFT, "sketch_recipe");
            lookUp(InputConstants.MOUSE_BUTTON_RIGHT, "sketch_uses");
            hover(context, 144 + 14 + 21, 40);
            lookUp(InputConstants.MOUSE_BUTTON_LEFT, "objective_recipe");
            hover(context, 72, 128);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(1);
            hover(context, 100, 128);
            context.waitTicks(3);
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(20);
            check("dragging a page by a sketch is not a click", context.computeOnClient(minecraft -> minecraft.screen instanceof BookScreen));
            if (context.computeOnClient(minecraft -> RecipeViewer.isThere())) {
                context.runOnClient(minecraft -> RecipeViewer.show(new ItemStack(Items.STONECUTTER), true));
                context.waitFor(minecraft -> !(minecraft.screen instanceof BookScreen));
                context.waitTicks(5);
                context.takeScreenshot("station_uses");
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                context.waitForScreen(BookScreen.class);
            }

            game.getServer().runCommand("marginalia complete @a fieldnotes:journal/out_and_about#stretch");
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(25);
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(25);
            context.takeScreenshot("sketch_mobs");
            hover(context, 20, 150);
            context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(1);
            hover(context, 80, 150);
            context.waitTicks(10);
            context.takeScreenshot("sketch_bending");
            context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(20);
        }
        check("leaving with the book open is safe", context.computeOnClient(minecraft -> minecraft.level == null));
    }

    private void lookUp(int button, String shot) {
        context.getInput().pressMouse(button);
        if (context.computeOnClient(minecraft -> RecipeViewer.isThere())) {
            context.waitFor(minecraft -> minecraft.screen != null && !(minecraft.screen instanceof BookScreen));
            context.waitTicks(5);
            context.takeScreenshot(shot);
            check("others still see the book open", context.computeOnClient(minecraft -> minecraft.player.isUsingItem()));
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(3);
        } else {
            context.waitTicks(3);
            check("nothing opens without a recipe viewer", context.computeOnClient(minecraft -> minecraft.screen instanceof BookScreen));
        }
    }
}
