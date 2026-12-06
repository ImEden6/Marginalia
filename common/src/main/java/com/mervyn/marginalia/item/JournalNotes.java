package com.mervyn.marginalia.item;

import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Edit;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.network.EditPayload;
import com.mervyn.marginalia.network.OpenedPayload;
import com.mervyn.marginalia.quest.Pockets;
import com.mervyn.marginalia.quest.QuestSavedData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class JournalNotes {

    public static void opened(ServerPlayer player, OpenedPayload payload) {
        ItemStack stack = Pockets.at(player, payload.slot());
        String book = JournalItem.book(stack, library());
        if (book != null && !stack.has(ModItems.ANNOTATIONS.get())) {
            stack.set(ModItems.ANNOTATIONS.get(), QuestSavedData.of(player.level().getServer()).annotations(player.getUUID(), book));
        }
    }

    public static void edit(ServerPlayer player, EditPayload payload) {
        ItemStack stack = Pockets.at(player, payload.slot());
        String book = JournalItem.book(stack, library());
        if (book == null || payload.edit() instanceof Edit.Slide(String printed, var spot) && library().printed(printed) == null) {
            player.inventoryMenu.sendAllDataToRemote();
            return;
        }
        Annotations before = JournalItem.annotations(stack);
        Annotations after = before.apply(payload.edit(), player.getStringUUID(), player.getGameProfile().name());
        if (after.equals(before)) {
            player.inventoryMenu.sendAllDataToRemote();
            return;
        }
        stack.set(ModItems.ANNOTATIONS.get(), after);
        QuestSavedData.of(player.level().getServer()).remember(player.getUUID(), book, after);
    }

    public static void wear(ServerPlayer player, Function<String, QuestProgress> progress) {
        for (ItemStack stack : player.getInventory()) {
            String id = JournalItem.book(stack, library());
            Book book = id == null ? null : library().books().get(id);
            int wear = book == null ? 0 : library().percentDone(book, progress);
            if (wear > JournalItem.wear(stack)) {
                stack.set(ModItems.WEAR.get(), wear);
            }
        }
    }

    public static void died(ServerPlayer player) {
        List<ItemStack> kept = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            String book = JournalItem.book(Pockets.at(player, slot), library());
            if (book != null && library().books().containsKey(book) && library().books().get(book).keepOnDeath()) {
                kept.add(player.getInventory().removeItemNoUpdate(slot));
            }
        }
        if (!kept.isEmpty()) {
            QuestSavedData.of(player.level().getServer()).keep(player.getUUID(), kept);
        }
    }

    public static void giveBack(ServerPlayer player) {
        if (player.isAlive()) {
            QuestSavedData.of(player.level().getServer()).takeKept(player.getUUID()).forEach(stack -> Pockets.give(player, stack));
        }
    }

    private static Library library() {
        return BookFiles.loaded().library();
    }
}
