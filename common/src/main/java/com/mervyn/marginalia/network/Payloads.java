package com.mervyn.marginalia.network;

import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.client.EditScreen;
import com.mervyn.marginalia.editor.BookSaver;
import com.mervyn.marginalia.item.JournalNotes;
import com.mervyn.marginalia.quest.QuestEvents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class Payloads {

    public interface Registrar {

        <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Consumer<T> handler);

        <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<ServerPlayer, T> handler);
    }

    public static void register(Registrar registrar) {
        registrar.toClient(BooksPayload.TYPE, BooksPayload.CODEC, ClientLibrary::receive);
        registrar.toClient(ChapterPayload.TYPE, ChapterPayload.CODEC, ClientLibrary::receive);
        registrar.toClient(ProgressPayload.TYPE, ProgressPayload.CODEC, ClientLibrary::receive);
        registrar.toClient(NothingPayload.TYPE, NothingPayload.CODEC, ClientLibrary::receive);
        registrar.toClient(MayEditPayload.TYPE, MayEditPayload.CODEC, payload -> EditScreen.open());
        // Not a method reference: that loads EditScreen, and with it the client-only Screen, on dedicated servers.
        registrar.toClient(SavedPayload.TYPE, SavedPayload.CODEC, payload -> EditScreen.receive(payload));
        registrar.toServer(ClaimPayload.TYPE, ClaimPayload.CODEC, QuestEvents::claim);
        registrar.toServer(RepeatPayload.TYPE, RepeatPayload.CODEC, QuestEvents::repeat);
        registrar.toServer(ClickPayload.TYPE, ClickPayload.CODEC, QuestEvents::click);
        registrar.toServer(OpenedPayload.TYPE, OpenedPayload.CODEC, JournalNotes::opened);
        registrar.toServer(EditPayload.TYPE, EditPayload.CODEC, JournalNotes::edit);
        registrar.toServer(AskToEditPayload.TYPE, AskToEditPayload.CODEC, (player, payload) -> BookSaver.ask(player));
        registrar.toServer(SavePayload.TYPE, SavePayload.CODEC, BookSaver::receive);
    }
}
