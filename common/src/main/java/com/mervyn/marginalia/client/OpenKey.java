package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.item.JournalItem;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;

import java.util.stream.IntStream;

public class OpenKey {

    public static final KeyMapping KEY = new KeyMapping("key.marginalia.open", InputConstants.KEY_K, KeyMapping.Category.MISC);

    public static void tick(Minecraft minecraft) {
        while (KEY.consumeClick()) {
            if (minecraft.player != null && !BookScreen.isOpen()) {
                Inventory inventory = minecraft.player.getInventory();
                IntStream.concat(IntStream.of(inventory.getSelectedSlot()), IntStream.range(0, inventory.getContainerSize()))
                        .filter(slot -> opens(inventory, slot))
                        .findFirst().ifPresent(slot -> open(minecraft, slot));
            }
        }
    }

    private static void open(Minecraft minecraft, int slot) {
        if (slot == minecraft.player.getInventory().getSelectedSlot()) {
            minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
        } else {
            BookScreen.open(slot);
        }
    }

    private static boolean opens(Inventory inventory, int slot) {
        String id = JournalItem.book(inventory.getItem(slot), ClientLibrary.library());
        Book book = id == null ? null : ClientLibrary.library().books().get(id);
        return book != null && book.quickOpen();
    }
}
