package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class IndexRow implements Block {

    private static final int TEXT_X = 18;
    private static final Identifier REWARD = Constants.id("book/reward");

    private final boolean chapter;
    private final List<FormattedCharSequence> title;
    private final FormattedCharSequence tally;
    private final int tallyWidth;
    private final ItemStack icon;
    private final boolean optional;
    private final boolean done;
    private final boolean locked;
    private final boolean reward;
    private final Runnable open;
    private final Moments moments;
    private final String quest;

    private IndexRow(Font font, boolean chapter, Moments moments, String quest, Component title, Component tally, ItemStack icon, boolean optional, boolean done, boolean locked, boolean reward, Runnable open) {
        this.chapter = chapter;
        this.title = font.split(title, Page.TEXT_WIDTH - TEXT_X - (tally == CommonComponents.EMPTY ? 0 : font.width(tally) + 2) - (reward ? 11 : 0));
        this.tally = tally.getVisualOrderText();
        this.tallyWidth = font.width(tally);
        this.icon = icon;
        this.optional = optional;
        this.done = done;
        this.locked = locked;
        this.reward = reward;
        this.open = open;
        this.moments = moments;
        this.quest = quest;
    }

    public static IndexRow chapter(Font font, Component title, ItemStack icon, int done, int total, Runnable open) {
        return new IndexRow(font, true, null, "", title.copy().withStyle(style -> style.withBold(true)), total == 0 ? CommonComponents.EMPTY : Component.translatable("marginalia.tally", done, total), icon, false, false, false, false, open);
    }

    public static IndexRow quest(Font font, Moments moments, String quest, Component title, boolean optional, boolean done, boolean locked, boolean reward, Runnable open) {
        return new IndexRow(font, false, moments, quest, title, CommonComponents.EMPTY, ItemStack.EMPTY, optional, done, locked, reward, open);
    }

    @Override
    public int height() {
        int text = title.size() * TextBlock.LINE_HEIGHT;
        return chapter ? Math.max(16, text + 4) : text + 1;
    }

    private boolean isOver(int mouseX, int mouseY) {
        return mouseX >= 0 && mouseX < Page.TEXT_WIDTH && mouseY >= 0 && mouseY < height();
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        boolean hovered = isOver(mouseX, mouseY);
        int textY = chapter ? 4 : 1;
        if (chapter) {
            canvas.item(icon, 0, 0);
        } else {
            Marks.box(canvas, 5, 0, optional);
            Marks.tick(canvas, 5, 0, moments.tick(quest, done));
        }
        for (int i = 0; i < title.size(); i++) {
            canvas.text(title.get(i), TEXT_X, textY + i * TextBlock.LINE_HEIGHT, hovered ? Ink.ink().link() : done ? Ink.ink().faded() : locked ? Ink.ink().faint() : Ink.ink().text());
        }
        canvas.text(tally, Page.TEXT_WIDTH - tallyWidth, textY, Ink.ink().faded());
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
