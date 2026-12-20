package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Spot;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class Page {

    public static final int WIDTH = Spot.PAGE_WIDTH;
    public static final int HEIGHT = Spot.PAGE_HEIGHT;
    public static final int MARGIN = (WIDTH - Spot.TEXT_WIDTH) / 2;
    public static final int TEXT_WIDTH = Spot.TEXT_WIDTH;
    private static final int TOP = 13;
    private static final int BOTTOM = HEIGHT - 20;

    public record Piece(int widget, Block block, int x, int y) {

        public int left() {
            return x + block.left();
        }

        public int right() {
            return left() + block.width();
        }

        public int bottom() {
            return y + block.height();
        }

        void draw(PageCanvas canvas, int mouseX, int mouseY) {
            canvas.push();
            canvas.move(x, y);
            block.draw(canvas, mouseX - x, mouseY - y);
            canvas.pop();
        }
    }

    private final List<Piece> stacked = new ArrayList<>();
    private final List<Piece> loose = new ArrayList<>();
    private int next = TOP;
    private int bottom = BOTTOM;

    public void add(Block block, int gap) {
        add(block, gap, stacked.size());
    }

    public void add(Block block, int gap, int widget) {
        int y = stacked.isEmpty() ? TOP : next + gap;
        stacked.add(new Piece(widget, block, MARGIN, y));
        next = y + block.height();
    }

    public void put(Block block, Spot at, int widget) {
        loose.add(new Piece(widget, block, at.x() - block.left(), at.y()));
    }

    public void addAtBottom(Block block) {
        bottom -= block.height();
        stacked.add(new Piece(stacked.size(), block, MARGIN, bottom));
    }

    public List<Piece> pieces() {
        return Stream.concat(stacked.stream(), loose.stream()).toList();
    }

    public boolean fits(Block block, int gap) {
        return next + gap + block.height() <= bottom;
    }

    public boolean isOverfull() {
        return next > bottom;
    }

    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        pieces().forEach(piece -> piece.draw(canvas, mouseX, mouseY));
    }

    public boolean click(int mouseX, int mouseY) {
        return pieces().reversed().stream().anyMatch(piece -> piece.block.click(mouseX - piece.x, mouseY - piece.y));
    }

    public boolean wantsClick(int mouseX, int mouseY) {
        return pieces().stream().anyMatch(piece -> piece.block.wantsClick(mouseX - piece.x, mouseY - piece.y));
    }

    public ItemStack itemAt(int mouseX, int mouseY) {
        return pieces().reversed().stream().map(piece -> piece.block.itemAt(mouseX - piece.x, mouseY - piece.y))
                .filter(item -> !item.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
    }
}
