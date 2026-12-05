package com.mervyn.marginalia.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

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

    protected static Screen current() {
        return Minecraft.getInstance().screen;
    }

    protected void show() {
        Minecraft.getInstance().setScreen(this);
    }
}
