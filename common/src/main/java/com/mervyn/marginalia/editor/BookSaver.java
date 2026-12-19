package com.mervyn.marginalia.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.data.FileKind;
import com.mervyn.marginalia.data.Schema;
import com.mervyn.marginalia.network.MayEditPayload;
import com.mervyn.marginalia.network.SavePayload;
import com.mervyn.marginalia.network.SavedPayload;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.quest.LocationObjective;
import com.mervyn.marginalia.quest.QuestEvents;
import com.mervyn.marginalia.team.ServerConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class BookSaver {

    private static final String OWN_PACK = "marginalia_edits";
    private static final String FIRST_CHAPTER = "start";
    private static final Map<UUID, StringBuilder> ARRIVING = new HashMap<>();

    private static boolean mayEdit(ServerPlayer player) {
        return player.canUseGameMasterBlocks() && ServerConfig.allowsEditing(player.level().getServer().isDedicatedServer());
    }

    public static void ask(ServerPlayer player) {
        ARRIVING.remove(player.getUUID());
        if (mayEdit(player)) {
            Services.NETWORK.toPlayer(player, new MayEditPayload());
        } else {
            player.sendOverlayMessage(Component.translatable("marginalia.edit.not_allowed"));
        }
    }

    public static void receive(ServerPlayer player, SavePayload payload) {
        if (!mayEdit(player)) {
            answer(player, false, Component.translatable("marginalia.edit.not_allowed"));
            return;
        }
        StringBuilder text = ARRIVING.computeIfAbsent(player.getUUID(), id -> new StringBuilder());
        if (text.length() <= BookFiles.MAX_LENGTH) {
            text.append(payload.part());
        }
        if (payload.last()) {
            ARRIVING.remove(player.getUUID());
            try {
                save(player, payload.kind(), payload.id(), payload.basedOn(), text.toString());
            } catch (Exception e) {
                Constants.LOG.error("Could not save {}", payload.id(), e);
                answer(player, false, Component.translatable("marginalia.edit.not_saved", String.valueOf(e.getMessage())));
            }
        }
    }

    private static void answer(ServerPlayer player, boolean worked, Component message) {
        Services.NETWORK.toPlayer(player, new SavedPayload(worked, message));
    }

    private static void save(ServerPlayer player, FileKind kind, String id, int basedOn, String text) throws IOException {
        String current = BookFiles.loaded().source(kind, id);
        if (current == null ? basedOn != Draft.NEW : current.hashCode() != basedOn) {
            answer(player, false, Component.translatable("marginalia.edit.changed_meanwhile"));
            return;
        }
        MinecraftServer server = player.level().getServer();
        JsonObject json = Schema.upgrade(JsonParser.parseString(text).getAsJsonObject());
        List<String> problems = switch (kind) {
            case CHAPTER -> LocationObjective.problems(new Library(Map.of(), Map.of(id, BookCodecs.chapter(json))), server);
            case BOOK -> {
                BookCodecs.book(json);
                yield List.of();
            }
        };
        if (json.toString().length() > BookFiles.MAX_LENGTH) {
            answer(player, false, Component.translatable("marginalia.edit.too_long"));
            return;
        }
        Path pack = write(server, kind, id, json);
        String name = pack.getFileName().toString();
        Component done = problems.stream().findFirst()
                .map(problem -> Component.translatable("marginalia.edit.saved_but", name, problem))
                .orElseGet(() -> Component.translatable("marginalia.edit.saved", name));
        publish(server, pack, kind, id, json).whenComplete((nothing, error) -> answer(player, error == null,
                error == null ? done : Component.translatable("marginalia.edit.not_saved", String.valueOf(error.getMessage()))));
    }

    public static CompletableFuture<Void> create(MinecraftServer server, String book) throws IOException {
        String path = Identifier.parse(book).getPath();
        String title = path.substring(path.lastIndexOf('/') + 1).replace('_', ' ');
        String chapter = book + "/" + FIRST_CHAPTER;
        if (BookFiles.loaded().source(FileKind.CHAPTER, chapter) == null) {
            write(server, FileKind.CHAPTER, chapter, freshChapter());
        }
        JsonArray chapters = new JsonArray();
        chapters.add(chapter);
        JsonObject json = new JsonObject();
        json.addProperty("schema_version", Schema.VERSION);
        json.addProperty("title", title.substring(0, 1).toUpperCase(Locale.ROOT) + title.substring(1));
        json.add("chapters", chapters);
        return publish(server, write(server, FileKind.BOOK, book, json), FileKind.BOOK, book, json);
    }

    public static JsonObject freshChapter() {
        JsonObject spread = new JsonObject();
        spread.addProperty("id", "page_1");
        spread.add("left", new JsonArray());
        spread.add("right", new JsonArray());
        JsonArray spreads = new JsonArray();
        spreads.add(spread);
        JsonObject json = new JsonObject();
        json.addProperty("schema_version", Schema.VERSION);
        json.addProperty("title", Component.translatable("marginalia.edit.new.chapter").getString());
        json.addProperty("icon", "minecraft:writable_book");
        json.add("spreads", spreads);
        return json;
    }

    private static Path write(MinecraftServer server, FileKind kind, String id, JsonObject json) throws IOException {
        Identifier file = kind.file(id);
        boolean unread = BookFiles.loaded().source(kind, id) == null && server.getResourceManager().getResource(file).isPresent();
        if (unread || BookFiles.loaded().broken().contains(file)) {
            throw new IllegalArgumentException(file + " is there already but can't be read, fix or delete it first");
        }
        Path packs = server.getWorldPath(LevelResource.DATAPACK_DIR);
        Path pack = server.getResourceManager().getResource(file).map(found -> folderOf(packs, found.sourcePackId()))
                .orElseGet(() -> folderFor(server, packs, file.getNamespace()));
        if (pack == null) {
            pack = packs.resolve(OWN_PACK);
            PackFolder.describe(pack, PackType.SERVER_DATA, Component.translatable("marginalia.edit.pack"));
        }
        Path inside = Path.of("data", file.getNamespace(), file.getPath());
        if (!inside.equals(inside.normalize())) {
            throw new IllegalArgumentException(id + " can't be used as a file name");
        }
        PackFolder.write(pack.resolve(inside), JsonText.write(json));
        return pack;
    }

    private static CompletableFuture<Void> publish(MinecraftServer server, Path pack, FileKind kind, String id, JsonObject json) {
        BookFiles.readAgain(server.getResourceManager());
        if (json.toString().equals(BookFiles.loaded().source(kind, id))) {
            QuestEvents.booksChanged(server);
            return CompletableFuture.completedFuture(null);
        }
        return enable(server, pack);
    }

    public static CompletableFuture<Void> enable(MinecraftServer server, Path pack) {
        server.getPackRepository().reload();
        Set<String> selected = new LinkedHashSet<>(server.getPackRepository().getSelectedIds());
        selected.add(PackFolder.ID_PREFIX + pack.getFileName());
        return server.reloadResources(selected);
    }

    private static Path folderFor(MinecraftServer server, Path packs, String namespace) {
        return server.getPackRepository().getSelectedIds().stream().map(pack -> folderOf(packs, pack))
                .filter(folder -> folder != null && Files.isDirectory(folder.resolve("data").resolve(namespace).resolve(Constants.MOD_ID)))
                .reduce((lower, higher) -> higher).orElse(null);
    }

    private static Path folderOf(Path packs, String pack) {
        if (!pack.startsWith(PackFolder.ID_PREFIX)) {
            return null;
        }
        Path folder = packs.resolve(pack.substring(PackFolder.ID_PREFIX.length()));
        return Files.isDirectory(folder) ? folder : null;
    }
}
