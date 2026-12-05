package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Edit;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.item.ModItems;
import com.mervyn.marginalia.network.EditPayload;
import com.mervyn.marginalia.network.OpenedPayload;
import com.mervyn.marginalia.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class HeldJournal {

    private final Player player = Minecraft.getInstance().player;
    private final int slot;

    public HeldJournal(int slot) {
        this.slot = slot;
        if (!stack().has(ModItems.ANNOTATIONS.get())) {
            Services.NETWORK.toServer(new OpenedPayload(slot));
        }
    }

    private ItemStack stack() {
        return player.getInventory().getItem(slot);
    }

    public boolean isStillThere(String book) {
        return book.equals(JournalItem.book(stack(), ClientLibrary.library()));
    }

    public Annotations annotations() {
        return JournalItem.annotations(stack());
    }

    public boolean wrote(Note note) {
        return note.writer().equals(player.getStringUUID());
    }

    public void edit(Edit edit) {
        Annotations before = annotations();
        Annotations after = before.apply(edit, player.getStringUUID(), player.getGameProfile().name());
        if (!after.equals(before)) {
            stack().set(ModItems.ANNOTATIONS.get(), after);
            Services.NETWORK.toServer(new EditPayload(slot, edit));
        }
    }
}
