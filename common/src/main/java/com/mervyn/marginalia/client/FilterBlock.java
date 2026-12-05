package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class FilterBlock implements Block {

    private static final Identifier ACTIVE = Constants.id("book/filter_active");
    private static final Identifier ACTIVE_ON = Constants.id("book/filter_active_on");
    private static final Identifier REWARDS = Constants.id("book/filter_reward");
    private static final Identifier REWARDS_ON = Constants.id("book/filter_reward_on");
    private static final int ACTIVE_X = Page.TEXT_WIDTH - 27;
    private static final int REWARDS_X = Page.TEXT_WIDTH - 12;
    private static final int SIZE = 12;

    private final IndexFilter filter;
    private final Runnable changed;

    public FilterBlock(IndexFilter filter, Runnable changed) {
        this.filter = filter;
        this.changed = changed;
    }

    @Override
    public int height() {
        return SIZE + 1;
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        canvas.sprite(filter.active() ? ACTIVE_ON : ACTIVE, ACTIVE_X, 0, SIZE, SIZE);
        canvas.sprite(filter.rewards() ? REWARDS_ON : REWARDS, REWARDS_X, 0, SIZE, SIZE);
        if (isOver(mouseX, mouseY, ACTIVE_X)) {
            canvas.tooltip(Component.translatable("marginalia.filter.active"));
            canvas.handCursor();
        } else if (isOver(mouseX, mouseY, REWARDS_X)) {
            canvas.tooltip(Component.translatable("marginalia.filter.rewards"));
            canvas.handCursor();
        }
    }

    @Override
    public boolean click(int mouseX, int mouseY) {
        if (isOver(mouseX, mouseY, ACTIVE_X)) {
            filter.toggleActive();
        } else if (isOver(mouseX, mouseY, REWARDS_X)) {
            filter.toggleRewards();
        } else {
            return false;
        }
        BookSounds.pencil();
        changed.run();
        return true;
    }

    private static boolean isOver(int mouseX, int mouseY, int x) {
        return mouseX >= x && mouseX < x + SIZE && mouseY >= 0 && mouseY < SIZE;
    }
}
