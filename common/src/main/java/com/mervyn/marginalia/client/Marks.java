package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.resources.Identifier;

public class Marks {

    private static final Identifier BOX = Constants.id("book/box");
    private static final Identifier OPTIONAL_BOX = Constants.id("book/box_optional");
    private static final Identifier TICK = Constants.id("book/tick");

    public static void box(PageCanvas canvas, int x, int y) {
        box(canvas, x, y, false);
    }

    public static void box(PageCanvas canvas, int x, int y, boolean optional) {
        canvas.sprite(optional ? OPTIONAL_BOX : BOX, x, y, 10, 10);
    }

    public static void tick(PageCanvas canvas, int x, int y, float drawn) {
        canvas.spriteFromLeft(TICK, x + 1, y - 3, 12, 11, Math.round(12 * drawn));
    }
}
