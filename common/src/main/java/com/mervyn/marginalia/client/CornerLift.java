package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.resources.Identifier;

public class CornerLift {

    private static final int SIZE = 14;
    private static final int FRAMES = 3;
    private static final float WAIT = -4 / 3F;
    private static final float UP = 30;
    private static final float DOWN = 40;

    private final Identifier[] frames = new Identifier[FRAMES];
    private final boolean right;
    private float lift = WAIT;

    public CornerLift(boolean right) {
        this.right = right;
        for (int i = 0; i < FRAMES; i++) {
            frames[i] = Constants.id("book/corner_" + (right ? "right_" : "left_") + i);
        }
    }

    public void move(boolean hovered, float elapsed) {
        if (ClientConfig.reducedMotion()) {
            lift = hovered ? FRAMES : WAIT;
        } else if (hovered) {
            lift = Math.min(FRAMES, lift + elapsed / UP);
        } else {
            lift = lift <= 0 ? WAIT : lift - elapsed / DOWN;
        }
    }

    public void drop() {
        lift = WAIT;
    }

    public void draw(PageCanvas canvas, int left, int top) {
        if (lift > 0) {
            canvas.sprite(frames[(int) Math.ceil(lift) - 1], right ? left + 2 * Page.WIDTH - SIZE : left, top + Page.HEIGHT - SIZE, SIZE, SIZE);
        }
    }
}
