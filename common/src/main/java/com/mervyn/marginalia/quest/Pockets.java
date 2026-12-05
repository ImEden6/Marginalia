package com.mervyn.marginalia.quest;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

public class Pockets {

    public static int count(ServerPlayer player, Predicate<ItemStack> wanted) {
        return player.getInventory().clearOrCountMatchingItems(wanted, 0, player.inventoryMenu.getCraftSlots());
    }

    public static int take(ServerPlayer player, Predicate<ItemStack> wanted, int count) {
        int taken = player.getInventory().clearOrCountMatchingItems(wanted, count, player.inventoryMenu.getCraftSlots());
        player.containerMenu.broadcastChanges();
        return taken;
    }

    public static ItemStack at(ServerPlayer player, int slot) {
        return slot >= 0 && slot < player.getInventory().getContainerSize() ? player.getInventory().getItem(slot) : ItemStack.EMPTY;
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack);
    }
}
