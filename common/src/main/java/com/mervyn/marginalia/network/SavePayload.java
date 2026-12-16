package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.data.FileKind;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

public record SavePayload(FileKind kind, String id, int basedOn, String part, boolean last) implements CustomPacketPayload {

    public static final Type<SavePayload> TYPE = new Type<>(Constants.id("save"));
    private static final int PART_LENGTH = 8000;
    public static final StreamCodec<ByteBuf, SavePayload> CODEC = StreamCodec.composite(
            FileKind.CODEC, SavePayload::kind,
            ByteBufCodecs.STRING_UTF8, SavePayload::id,
            ByteBufCodecs.INT, SavePayload::basedOn,
            ByteBufCodecs.stringUtf8(PART_LENGTH), SavePayload::part,
            ByteBufCodecs.BOOL, SavePayload::last,
            SavePayload::new);

    public static List<SavePayload> split(FileKind kind, String id, int basedOn, String json) {
        List<SavePayload> parts = new ArrayList<>();
        for (int from = 0; from < json.length(); from += PART_LENGTH) {
            int to = Math.min(json.length(), from + PART_LENGTH);
            parts.add(new SavePayload(kind, id, basedOn, json.substring(from, to), to == json.length()));
        }
        return parts;
    }

    @Override
    public Type<SavePayload> type() {
        return TYPE;
    }
}
