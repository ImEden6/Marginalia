package com.mervyn.marginalia.client;

import java.util.ArrayList;
import java.util.List;

public class Page {

    public static final int WIDTH = 144;
    public static final int HEIGHT = 184;
    public static final int MARGIN = 14;
    public static final int TEXT_WIDTH = WIDTH - 2 * MARGIN;
    private static final int TOP = 13;
    private static final int BOTTOM = HEIGHT - 20;

    private record Placed(Block block, int y) {
    }

    private final List<Placed> blocks = new ArrayList<>();
    private int next = TOP;

    public void add(Block block, int gap) {
        int y = blocks.isEmpty() ? TOP : next + gap;
        blocks.add(new Placed(block, y));
        next = y + block.height();
    }

    public boolean fits(Block block, int gap) {
        return next + gap + block.height() <= BOTTOM;
    }

    public boolean isOverfull() {
        return next > BOTTOM;
    }

    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        for (Placed placed : blocks) {
            canvas.push();
            canvas.move(MARGIN, placed.y);
            placed.block.draw(canvas, mouseX - MARGIN, mouseY - placed.y);
            canvas.pop();
        }
    }

    public boolean click(int mouseX, int mouseY) {
        for (Placed placed : blocks) {
            if (placed.block.click(mouseX - MARGIN, mouseY - placed.y)) {
                return true;
            }
        }
        return false;
    }
}
