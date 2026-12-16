package com.mervyn.marginalia.data;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

public enum FileKind {
    CHAPTER("marginalia/chapter"), BOOK("marginalia/book");

    public static final StreamCodec<ByteBuf, FileKind> CODEC = ByteBufCodecs.VAR_INT.map(index -> values()[index], FileKind::ordinal);

    private final String folder;

    FileKind(String folder) {
        this.folder = folder;
    }

    public String folder() {
        return folder;
    }

    public Identifier file(String id) {
        return Identifier.parse(id).withPath(path -> folder + "/" + path + ".json");
    }
}
