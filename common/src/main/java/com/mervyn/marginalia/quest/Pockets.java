package com.mervyn.marginalia.quest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class Pockets {

    public static int count(ServerPlayer player, Predicate<ItemStack> wanted) {
        return player.getInventory().clearOrCountMatchingItems(wanted, 0, player.inventoryMenu.getCraftSlots());
    }

    public static int take(ServerPlayer player, Predicate<ItemStack> wanted, int count) {
        List<ItemStack> plainFirst = Stream.concat(player.getInventory().getNonEquipmentItems().stream(), Stream.of(player.getOffhandItem()))
                .filter(stack -> wanted.test(stack) && !hasThingsInside(stack))
                .sorted(Comparator.comparing(stack -> !stack.getComponentsPatch().isEmpty()))
                .toList();
        int left = count;
        for (ItemStack stack : plainFirst) {
            int taken = Math.min(left, stack.getCount());
            stack.shrink(taken);
            left -= taken;
        }
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        return count - left;
    }

    private static boolean hasThingsInside(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().findAny().isPresent()
                || !stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty();
    }

    public static ItemStack at(ServerPlayer player, int slot) {
        return slot >= 0 && slot < player.getInventory().getContainerSize() ? player.getInventory().getItem(slot) : ItemStack.EMPTY;
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack);
    }
}
