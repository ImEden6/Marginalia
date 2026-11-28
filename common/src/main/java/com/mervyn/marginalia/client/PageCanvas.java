package com.mervyn.marginalia.client;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2f;

public class PageCanvas {

    private final GuiGraphicsExtractor graphics;
    private final Font font;
    private final int mouseX;
    private final int mouseY;
    private int clipLeft = Integer.MIN_VALUE;
    private int clipRight = Integer.MAX_VALUE;

    public PageCanvas(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY) {
        this.graphics = graphics;
        this.font = font;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    public void sprite(Identifier sprite, int x, int y, int width, int height) {
        sprite(sprite, x, y, width, height, 1);
    }

    public void sprite(Identifier sprite, int x, int y, int width, int height, float alpha) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height, alpha);
    }

    public void picture(Identifier texture, int x, int y, int width, int height) {
        graphics.blit(texture, x, y, x + width, y + height, 0, 1, 0, 1);
    }

    public void text(FormattedCharSequence line, int x, int y, int colour) {
        graphics.text(font, line, x, y, colour, false);
    }

    public void item(ItemStack stack, int x, int y) {
        float left = graphics.pose().transformPosition(x, y, new Vector2f()).x;
        float right = graphics.pose().transformPosition(x + 16, y, new Vector2f()).x;
        if (right > clipLeft && left < clipRight) {
            graphics.fakeItem(stack, x, y);
        }
    }

    public void count(ItemStack stack, int x, int y) {
        graphics.itemDecorations(font, stack, x, y);
    }

    public void tooltip(ItemStack stack) {
        graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
    }

    public void tooltip(Component text) {
        graphics.setTooltipForNextFrame(font, text, mouseX, mouseY);
    }

    public void handCursor() {
        graphics.requestCursor(CursorTypes.POINTING_HAND);
    }

    public void push() {
        graphics.pose().pushMatrix();
    }

    public void pop() {
        graphics.pose().popMatrix();
    }

    public void move(float x, float y) {
        graphics.pose().translate(x, y);
    }

    public void stretch(float x, float y) {
        graphics.pose().scale(x, y);
    }

    public void clip(int left, int top, int right, int bottom) {
        graphics.enableScissor(left, top, right, bottom);
        clipLeft = left;
        clipRight = right;
    }

    public void unclip() {
        graphics.disableScissor();
        clipLeft = Integer.MIN_VALUE;
        clipRight = Integer.MAX_VALUE;
    }
}
