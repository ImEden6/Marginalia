package com.mervyn.marginalia.editor;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.pack.PackMetadataSection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class PackFolder {

    public static final String ID_PREFIX = "file/";

    public static void describe(Path pack, PackType type, Component description) throws IOException {
        if (Files.exists(pack.resolve("pack.mcmeta"))) {
            return;
        }
        PackMetadataSection about = new PackMetadataSection(description, SharedConstants.getCurrentVersion().packVersion(type).minorRange());
        JsonObject json = new JsonObject();
        json.add("pack", PackMetadataSection.forPackType(type).codec().encodeStart(JsonOps.INSTANCE, about).getOrThrow());
        write(pack.resolve("pack.mcmeta"), JsonText.write(json));
    }

    public static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        Files.writeString(fresh, text);
        Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
