package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class HeadingBlock implements Block {

    private static final Identifier RULE = Constants.id("book/underline");

    private final TextBlock text;

    public HeadingBlock(Font font, Component title) {
        text = new TextBlock(font, title.copy().withStyle(style -> style.withBold(true)), Page.TEXT_WIDTH, Ink.ink().text(), true, link -> {
        });
    }

    @Override
    public int height() {
        return text.height() + 6;
    }

    @Override
    public void draw(PageCanvas canvas, int mouseX, int mouseY) {
        text.draw(canvas, mouseX, mouseY);
        canvas.sprite(RULE, 0, text.height() + 1, Page.TEXT_WIDTH, 5);
    }
}
