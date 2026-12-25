package com.mervyn.marginalia.item;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.quest.QuestEvents;
import com.mervyn.marginalia.quest.Touch;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class JournalItem extends Item {

    private static final int AS_LONG_AS_IT_TAKES = 72000;

    public JournalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            BookScreen.open(hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND);
        }
        player.startUsingItem(hand);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Touch touch = new Touch(context.getLevel(), context.getClickedPos(), context.getClickedFace());
        if (context.getPlayer() == null || !context.getPlayer().isSecondaryUseActive() || !Services.TRANSFER.canDrain(touch)) {
            return InteractionResult.PASS;
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            QuestEvents.touch(player, touch);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity reader) {
        return AS_LONG_AS_IT_TAKES;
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

    public static int wear(ItemStack stack) {
        return stack.getOrDefault(ModItems.WEAR.get(), 0);
    }

    public static boolean isCarriedBy(Player player) {
        return player.getInventory().contains(stack -> stack.is(ModItems.JOURNAL.get()));
    }
}
