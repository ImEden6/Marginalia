package com.mervyn.marginalia.editor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.data.Schema;
import com.mervyn.marginalia.network.MayEditPayload;
import com.mervyn.marginalia.network.SavePayload;
import com.mervyn.marginalia.network.SavedPayload;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.quest.QuestEvents;
import com.mervyn.marginalia.team.ServerConfig;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class BookSaver {

    private static final String OWN_PACK = "marginalia_edits";
    private static final String FOLDER_PACK = "file/";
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
                save(player, payload.chapter(), payload.basedOn(), text.toString());
            } catch (Exception e) {
                Constants.LOG.error("Could not save {}", payload.chapter(), e);
                answer(player, false, Component.translatable("marginalia.edit.not_saved", String.valueOf(e.getMessage())));
            }
        }
    }

    private static void answer(ServerPlayer player, boolean worked, Component message) {
        Services.NETWORK.toPlayer(player, new SavedPayload(worked, message));
    }

    private static void save(ServerPlayer player, String chapter, int basedOn, String text) throws IOException {
        String current = BookFiles.loaded().chapters().get(chapter);
        if (current == null || current.hashCode() != basedOn) {
            answer(player, false, Component.translatable("marginalia.edit.changed_meanwhile"));
            return;
        }
        JsonObject json = Schema.upgrade(JsonParser.parseString(text).getAsJsonObject());
        BookCodecs.chapter(json);
        if (json.toString().length() > BookFiles.MAX_LENGTH) {
            answer(player, false, Component.translatable("marginalia.edit.too_long"));
            return;
        }
        MinecraftServer server = player.level().getServer();
        Identifier id = BookFiles.chapterFile(chapter);
        Path packs = server.getWorldPath(LevelResource.DATAPACK_DIR);
        Path pack = folderOf(packs, server.getResourceManager().getResource(id).orElseThrow());
        if (pack == null) {
            pack = packs.resolve(OWN_PACK);
            describe(pack);
        }
        write(pack.resolve("data").resolve(id.getNamespace()).resolve(id.getPath()), JsonText.write(json));
        Component done = Component.translatable("marginalia.edit.saved", pack.getFileName().toString());

        BookFiles.readAgain(server.getResourceManager());
        if (json.toString().equals(BookFiles.loaded().chapters().get(chapter))) {
            QuestEvents.booksChanged(server);
            answer(player, true, done);
            return;
        }
        server.getPackRepository().reload();
        Set<String> selected = new LinkedHashSet<>(server.getPackRepository().getSelectedIds());
        selected.add(FOLDER_PACK + pack.getFileName());
        server.reloadResources(selected).whenComplete((nothing, error) -> answer(player, error == null,
                error == null ? done : Component.translatable("marginalia.edit.not_saved", String.valueOf(error.getMessage()))));
    }

    private static Path folderOf(Path packs, Resource file) {
        String pack = file.sourcePackId();
        if (!pack.startsWith(FOLDER_PACK)) {
            return null;
        }
        Path folder = packs.resolve(pack.substring(FOLDER_PACK.length()));
        return Files.isDirectory(folder) ? folder : null;
    }

    private static void describe(Path pack) throws IOException {
        if (Files.exists(pack.resolve("pack.mcmeta"))) {
            return;
        }
        PackMetadataSection about = new PackMetadataSection(Component.translatable("marginalia.edit.pack"),
                SharedConstants.getCurrentVersion().packVersion(PackType.SERVER_DATA).minorRange());
        JsonObject json = new JsonObject();
        json.add("pack", PackMetadataSection.SERVER_TYPE.codec().encodeStart(JsonOps.INSTANCE, about).getOrThrow());
        write(pack.resolve("pack.mcmeta"), JsonText.write(json));
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        Files.writeString(fresh, text);
        Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
