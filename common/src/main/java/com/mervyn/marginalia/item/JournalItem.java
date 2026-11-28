package com.mervyn.marginalia.item;

import com.mervyn.marginalia.client.BookScreen;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public class JournalItem extends Item {

    public JournalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            BookScreen.open(player.getItemInHand(hand).get(ModItems.BOOK_ID.get()));
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.SUCCESS;
    }

    public static boolean isCarriedBy(Player player) {
        return player.getInventory().contains(stack -> stack.is(ModItems.JOURNAL.get()));
    }
}
