package com.mervyn.marginalia.client;

public interface Block {

    int height();

    void draw(PageCanvas canvas, int mouseX, int mouseY);

    default boolean click(int mouseX, int mouseY) {
        return false;
    }
}
