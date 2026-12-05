package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.BookToast;
import com.mervyn.marginalia.client.ClientConfig;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.client.IndexFilter;
import com.mervyn.marginalia.core.PageTurner;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.input.KeyEvent;

import java.lang.reflect.Field;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;
import static com.mervyn.marginalia.gametest.BookScreenTest.hover;

public class FeelTest implements FabricClientGameTest {

    private static final String LOGS = "fieldnotes:journal/first_steps#gather_logs";

    private ClientGameTestContext context;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            game.getServer().runCommand("marginalia give @a fieldnotes:journal");
            context.waitTicks(10);
            openBook();
            press(InputConstants.KEY_HOME);
            context.waitTicks(15);

            press(InputConstants.KEY_RIGHT);
            context.waitTicks(1);
            check("a leaf is in the air", !turner().isStill());
            press(InputConstants.KEY_LEFT);
            check("turning back heads for the index", turner().target() == 0);
            context.waitTicks(8);
            check("and lands on it", turner().isStill() && turner().nearSpread() == 0);

            hover(context, 292, 70);
            context.waitTicks(3);
            context.takeScreenshot("feel_tab_hovered");
            click();
            context.waitTicks(1);
            context.takeScreenshot("feel_riffle_or_turns");
            context.waitTicks(15);
            check("the last tab opens the last chapter", turner().target() == 4);
            press(InputConstants.KEY_HOME);
            context.waitTicks(2);
            context.takeScreenshot("feel_riffle_1");
            context.waitTicks(2);
            context.takeScreenshot("feel_riffle_2");
            context.waitTicks(12);
            check("home riffles to the index", turner().isStill() && turner().target() == 0);

            hold(230, 110);
            hover(context, 170, 110);
            context.waitTicks(5);
            check("the page is held up", turner().isHeld() && turner().nearSpread() == 0);
            context.takeScreenshot("feel_held");
            hover(context, 110, 110);
            context.waitTicks(5);
            context.takeScreenshot("feel_held_further");
            letGo();
            context.waitTicks(8);
            check("let go past the middle, it turns", turner().isStill() && turner().target() == 1);

            hold(20, 170);
            hover(context, 60, 170);
            context.waitTicks(5);
            context.takeScreenshot("feel_held_back");
            hover(context, 30, 170);
            context.waitTicks(5);
            letGo();
            context.waitTicks(8);
            check("let go early, it falls back", turner().isStill() && turner().target() == 1);
            press(InputConstants.KEY_HOME);
            context.waitTicks(10);
            context.setScreen(() -> null);

            game.getServer().runCommand("give @a minecraft:oak_log 8");
            context.waitFor(minecraft -> ClientLibrary.progress(LOGS).complete());
            check("the closed book tells you", context.computeOnClient(minecraft -> minecraft.getToastManager().getToast(BookToast.class, Toast.NO_TOKEN) != null));
            context.waitTicks(25);
            context.takeScreenshot("feel_toast");

            openBook();
            hover(context, 126, 155);
            click();
            context.waitTicks(3);
            check("the rewards filter is on", filter().rewards());
            context.takeScreenshot("feel_rewards_filter");
            context.setScreen(() -> null);

            set(ClientConfig.class, null, "reducedMotion", true);
            openBook();
            press(InputConstants.KEY_RIGHT);
            check("reduced motion turns at once", turner().isStill() && turner().nearSpread() == 1);
            context.waitTicks(2);
            context.takeScreenshot("feel_reduced_motion");
            context.setScreen(() -> null);
            set(ClientConfig.class, null, "reducedMotion", false);
        }
    }

    private void openBook() {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitForScreen(BookScreen.class);
        context.waitTicks(3);
    }

    private void press(int key) {
        context.runOnClient(minecraft -> {
            minecraft.screen.keyPressed(new KeyEvent(key, 0, 0));
            minecraft.screen.keyReleased(new KeyEvent(key, 0, 0));
        });
    }

    private void click() {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private void hold(int x, int y) {
        hover(context, x, y);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(1);
    }

    private void letGo() {
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private PageTurner turner() {
        return (PageTurner) get("turner");
    }

    private IndexFilter filter() {
        return (IndexFilter) get("filter");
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

    private static void set(Class<?> owner, Object on, String name, Object value) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.set(on, value);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
