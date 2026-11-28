package com.mervyn.marginalia.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public abstract class CanvasScreen extends Screen {

    protected CanvasScreen(Component title) {
        super(title);
    }

    protected abstract void draw(PageCanvas canvas, int mouseX, int mouseY);

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        draw(new PageCanvas(graphics, font, mouseX, mouseY), mouseX, mouseY);
    }

    protected void show() {
        Minecraft.getInstance().setScreen(this);
    }

    protected void playPageTurn() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9F + (float) Math.random() * 0.2F));
    }
}
