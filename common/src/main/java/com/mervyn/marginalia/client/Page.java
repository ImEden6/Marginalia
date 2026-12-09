package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Spot;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class Page {

    public static final int WIDTH = Spot.PAGE_WIDTH;
    public static final int HEIGHT = Spot.PAGE_HEIGHT;
    public static final int MARGIN = (WIDTH - Spot.TEXT_WIDTH) / 2;
    public static final int TEXT_WIDTH = Spot.TEXT_WIDTH;
    private static final int TOP = 13;
    private static final int BOTTOM = HEIGHT - 20;

    private record Placed(Block block, int y) {
    }

    private final List<Placed> blocks = new ArrayList<>();
    private int next = TOP;
    private int bottom = BOTTOM;

    public void add(Block block, int gap) {
        int y = blocks.isEmpty() ? TOP : next + gap;
        blocks.add(new Placed(block, y));
        next = y + block.height();
    }

    public void addAtBottom(Block block) {
        bottom -= block.height();
        blocks.add(new Placed(block, bottom));
    }

    public boolean fits(Block block, int gap) {
        return next + gap + block.height() <= bottom;
    }

    public boolean isOverfull() {
        return next > bottom;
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

    public ItemStack itemAt(int mouseX, int mouseY) {
        return blocks.stream().map(placed -> placed.block.itemAt(mouseX - MARGIN, mouseY - placed.y))
                .filter(item -> !item.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
    }
}
