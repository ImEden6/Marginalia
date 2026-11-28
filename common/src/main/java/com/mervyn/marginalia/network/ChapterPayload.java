package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.data.BookFiles;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ChapterPayload(String id, String json) implements CustomPacketPayload {

    public static final Type<ChapterPayload> TYPE = new Type<>(Constants.id("chapter"));
    public static final StreamCodec<ByteBuf, ChapterPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ChapterPayload::id,
            ByteBufCodecs.stringUtf8(BookFiles.MAX_LENGTH), ChapterPayload::json,
            ChapterPayload::new);

    @Override
    public Type<ChapterPayload> type() {
        return TYPE;
    }
}
