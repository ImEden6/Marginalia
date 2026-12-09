package com.mervyn.marginalia.client;

import net.minecraft.world.item.ItemStack;

public interface Block {

    int height();

    void draw(PageCanvas canvas, int mouseX, int mouseY);

    default boolean click(int mouseX, int mouseY) {
        return false;
    }

    default ItemStack itemAt(int mouseX, int mouseY) {
        return ItemStack.EMPTY;
    }
}
