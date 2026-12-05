package com.mervyn.marginalia.item;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Library;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class JournalItem extends Item {

    public JournalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            BookScreen.open(hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.SUCCESS;
    }

    public static ItemStack of(String book) {
        ItemStack stack = new ItemStack(ModItems.JOURNAL.get());
        stack.set(ModItems.BOOK_ID.get(), Identifier.parse(book));
        return stack;
    }

    public static String book(ItemStack stack, Library library) {
        if (!stack.is(ModItems.JOURNAL.get())) {
            return null;
        }
        Identifier id = stack.get(ModItems.BOOK_ID.get());
        if (id != null) {
            return id.toString();
        }
        return library.books().size() == 1 ? library.books().keySet().iterator().next() : null;
    }

    public static Annotations annotations(ItemStack stack) {
        return stack.getOrDefault(ModItems.ANNOTATIONS.get(), Annotations.EMPTY);
    }

    public static boolean isCarriedBy(Player player) {
        return player.getInventory().contains(stack -> stack.is(ModItems.JOURNAL.get()));
    }
}
