package com.mervyn.marginalia.ftb;

import com.google.gson.JsonObject;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.data.Schema;
import com.mervyn.marginalia.editor.BookSaver;
import com.mervyn.marginalia.editor.JsonText;
import com.mervyn.marginalia.editor.PackFolder;
import com.mervyn.marginalia.platform.Services;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class FtbImporter {

    private static final String REPORT = "import.txt";

    public record Done(int chapters, int quests, int losses, String report) {
    }

    public static Path source() {
        return Services.PLATFORM.getConfigDir().resolve("ftbquests/quests");
    }

    public static Path target(MinecraftServer server, Identifier book) {
        return server.getWorldPath(LevelResource.DATAPACK_DIR).resolve(book.toDebugFileName());
    }

    public static CompletableFuture<Done> run(MinecraftServer server, Identifier book) {
        Path pack = target(server, book);
        return CompletableFuture.supplyAsync(() -> {
            try {
                return write(server, book.toString(), pack);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }, Util.ioPool()).thenComposeAsync(done -> BookSaver.enable(server, pack).thenApply(nothing -> done), server);
    }

    private static Done write(MinecraftServer server, String book, Path pack) throws IOException {
        Path inside = Path.of(FtbImport.file("marginalia/book", book));
        if (!inside.equals(inside.normalize())) {
            throw new IOException(book + " can't be used as a file name");
        }
        Game game = new ServerGame(server, Services.PLATFORM.getConfigDir().toAbsolutePath().getParent());
        FtbImport made = new FtbImport(FtbFolder.read(source()), game, book, Schema.VERSION, BookFiles.MAX_LENGTH);
        Map<String, JsonObject> files = made.run();
        for (Map.Entry<String, JsonObject> file : files.entrySet()) {
            PackFolder.write(pack.resolve("data").resolve(file.getKey()), JsonText.write(file.getValue()));
        }
        PackFolder.write(pack.resolve(REPORT), made.report().write(Language.getInstance()::getOrDefault));
        PackFolder.describe(pack, PackType.SERVER_DATA, Component.translatable("marginalia.import.pack"));
        return new Done(made.chapters(), made.quests(), made.report().size(), pack.getFileName() + "/" + REPORT);
    }
}
