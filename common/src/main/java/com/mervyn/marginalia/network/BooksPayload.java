package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.data.BookFiles;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;

public record BooksPayload(Map<String, String> books, int chapters) implements CustomPacketPayload {

    public static final Type<BooksPayload> TYPE = new Type<>(Constants.id("books"));
    public static final StreamCodec<ByteBuf, BooksPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.stringUtf8(BookFiles.MAX_LENGTH)), BooksPayload::books,
            ByteBufCodecs.VAR_INT, BooksPayload::chapters,
            BooksPayload::new);

    @Override
    public Type<BooksPayload> type() {
        return TYPE;
    }
}
