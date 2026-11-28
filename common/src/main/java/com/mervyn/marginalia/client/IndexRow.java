package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class IndexRow implements Block {

    private static final int TEXT_X = 18;
    private static final Identifier BOX = Constants.id("book/box");
    private static final Identifier TICK = Constants.id("book/tick");
    private static final Identifier REWARD = Constants.id("book/reward");

    private final List<FormattedCharSequence> title;
    private final FormattedCharSequence tally;
    private final int tallyWidth;
    private final ItemStack icon;
    private final boolean done;
    private final boolean reward;
    private final Runnable open;

    private IndexRow(Font font, Component title, String tally, ItemStack icon, boolean done, boolean reward, Runnable open) {
        this.title = font.split(title, Page.TEXT_WIDTH - TEXT_X - (tally.isEmpty() ? 0 : font.width(tally) + 2) - (reward ? 11 : 0));
        this.tally = Component.literal(tally).getVisualOrderText();
        this.tallyWidth = font.width(tally);
        this.icon = icon;
        this.done = done;
        this.reward = reward;
        this.open = open;
    }

    public static IndexRow chapter(Font font, Component title, ItemStack icon, int done, int total, Runnable open) {
        return new IndexRow(font, title.copy().withStyle(style -> style.withBold(true)), total == 0 ? "" : done + "/" + total, icon, false, false, open);
    }

    public static IndexRow quest(Font font, Component title, boolean done, boolean reward, Runnable open) {
        return new IndexRow(font, title, "", ItemStack.EMPTY, done, reward, open);
    }

    private boolean isChapter() {
        return !icon.isEmpty();
    }

    @Override
    public int height() {
        int text = title.size() * TextBlock.LINE_HEIGHT;
        return isChapter() ? Math.max(16, text + 4) : text + 1;
    }

    private boolean isOver(int mouseX, int mouseY) {
        return mouseX >= 0 && mouseX < Page.TEXT_WIDTH && mouseY >= 0 && mouseY < height();
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        boolean hovered = isOver(mouseX, mouseY);
        int textY = isChapter() ? 4 : 1;
        if (isChapter()) {
            canvas.item(icon, 0, 0);
        } else {
            canvas.sprite(BOX, 6, 1, 9, 9);
            if (done) {
                canvas.sprite(TICK, 6, -2, 12, 12);
            }
        }
        for (int i = 0; i < title.size(); i++) {
            canvas.text(title.get(i), TEXT_X, textY + i * TextBlock.LINE_HEIGHT, hovered ? Ink.LINK : done ? Ink.FADED : Ink.DARK);
        }
        canvas.text(tally, Page.TEXT_WIDTH - tallyWidth, textY, Ink.FADED);
        if (reward) {
            canvas.sprite(REWARD, Page.TEXT_WIDTH - 9, 1, 9, 9);
        }
        if (hovered) {
            canvas.handCursor();
        }
    }

    @Override
    public boolean click(int mouseX, int mouseY) {
        if (isOver(mouseX, mouseY)) {
            open.run();
            return true;
        }
        return false;
    }
}
