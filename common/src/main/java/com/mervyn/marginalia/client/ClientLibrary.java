package com.mervyn.marginalia.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.network.BooksPayload;
import com.mervyn.marginalia.network.ChapterPayload;
import com.mervyn.marginalia.network.NothingPayload;
import com.mervyn.marginalia.network.ProgressPayload;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public class ClientLibrary {

    private static Library library = Library.EMPTY;
    private static final Map<String, QuestProgress> PROGRESS = new HashMap<>();
    private static int revision;

    private static Map<String, String> sources = Map.of();
    private static Map<String, String> bookSources = Map.of();
    private static Map<String, String> incomingBookSources = Map.of();
    private static Map<String, Book> incomingBooks = Map.of();
    private static final Map<String, String> INCOMING_SOURCES = new HashMap<>();
    private static final Map<String, Chapter> INCOMING_CHAPTERS = new HashMap<>();
    private static int awaited;

    public static Library library() {
        return library;
    }

    public static Book book(ItemStack journal) {
        String id = JournalItem.book(journal, library());
        return id == null ? null : library().books().get(id);
    }

    public static String source(FileKind kind, String id) {
        return (kind == FileKind.BOOK ? bookSources : sources).get(id);
    }

    public static QuestProgress progress(String quest) {
        return PROGRESS.getOrDefault(quest, QuestProgress.EMPTY);
    }

    public static int revision() {
        return revision;
    }

    public static void receive(BooksPayload payload) {
        Map<String, Book> books = new HashMap<>();
        payload.books().forEach((id, json) -> read(id, json, BookCodecs::book, books));
        incomingBooks = books;
        incomingBookSources = Map.copyOf(payload.books());
        INCOMING_CHAPTERS.clear();
        INCOMING_SOURCES.clear();
        awaited = payload.chapters();
        finishIfDone();
    }

    public static void receive(ChapterPayload payload) {
        read(payload.id(), payload.json(), BookCodecs::chapter, INCOMING_CHAPTERS);
        INCOMING_SOURCES.put(payload.id(), payload.json());
        awaited--;
        finishIfDone();
    }

    public static void receive(ProgressPayload payload) {
        if (payload.everything()) {
            PROGRESS.clear();
            Moments.forget();
            LiveSketch.forget();
        } else {
            payload.quests().forEach(ClientLibrary::notice);
        }
        PROGRESS.putAll(payload.quests());
        revision++;
    }

    public static void receive(NothingPayload payload) {
        Moments.cameUpEmpty(Library.questId(payload.quest(), payload.objective()));
    }

    private static void notice(String id, QuestProgress fresh) {
        Quest quest = library.quest(id);
        if (quest == null) {
            return;
        }
        QuestProgress old = progress(id);
        Moments.changed(id, quest, old, fresh);
        if (fresh.complete() && !old.complete() && !BookScreen.isOpen()) {
            BookToast.finished(TextBlock.styled(quest.title()));
        }
    }

    private static void finishIfDone() {
        if (awaited == 0) {
            library = new Library(incomingBooks, Map.copyOf(INCOMING_CHAPTERS));
            sources = Map.copyOf(INCOMING_SOURCES);
            bookSources = incomingBookSources;
            revision++;
        }
    }

    private static <T> void read(String id, String json, Function<JsonObject, T> parser, Map<String, T> into) {
        try {
            into.put(id, parser.apply(JsonParser.parseString(json).getAsJsonObject()));
        } catch (Exception e) {
            Constants.LOG.error("The server sent {}, which can't be read here: {}", id, e.getMessage());
        }
    }
}
