package com.mervyn.marginalia.data;

import com.mervyn.marginalia.quest.QuestEvents;
import com.mervyn.marginalia.team.ServerConfig;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Util;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.zip.CRC32;

public class FileWatcher {

    private static final int LOOK_INTERVAL = 10;

    private record Seen(String pack, Identifier file, long checksum) {
    }

    private static ResourceManager watched;
    private static CompletableFuture<Set<Seen>> looking;
    private static Set<Seen> before;
    private static Set<Seen> shown;

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % LOOK_INTERVAL != 0 || !ServerConfig.allowsEditing(server.isDedicatedServer())
                || server.getPlayerList().getPlayers().stream().noneMatch(player -> server.getPlayerList().isOp(player.nameAndId()))) {
            return;
        }
        ResourceManager manager = server.getResourceManager();
        if (watched != manager) {
            watched = manager;
            looking = null;
            before = null;
            shown = null;
        }
        if (looking != null) {
            if (!looking.isDone()) {
                return;
            }
            Set<Seen> now = looking.isCompletedExceptionally() ? null : looking.join();
            if (now != null && now.equals(before) && !now.equals(shown)) {
                shown = now;
                Set<String> known = Set.copyOf(BookFiles.loaded().problems());
                if (BookFiles.readAgain(manager)) {
                    QuestEvents.booksChanged(server);
                    QuestEvents.reportProblems(server, BookFiles.loaded().problems().stream().filter(problem -> !known.contains(problem)).toList());
                }
            }
            before = now;
        }
        List<PackResources> folders = manager.listPacks().filter(pack -> pack instanceof PathPackResources).toList();
        looking = CompletableFuture.supplyAsync(() -> look(folders), Util.ioPool());
    }

    private static Set<Seen> look(List<PackResources> folders) {
        Set<Seen> seen = new HashSet<>();
        for (PackResources pack : folders) {
            Map<Identifier, IoSupplier<InputStream>> files = new HashMap<>();
            for (String namespace : pack.getNamespaces(PackType.SERVER_DATA)) {
                for (FileKind kind : FileKind.values()) {
                    pack.listResources(PackType.SERVER_DATA, namespace, kind.folder(), files::put);
                }
            }
            files.forEach((file, contents) -> {
                try (InputStream stream = contents.get()) {
                    CRC32 checksum = new CRC32();
                    checksum.update(stream.readAllBytes());
                    seen.add(new Seen(pack.packId(), file, checksum.getValue()));
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
        return seen;
    }
}
