package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;

public record ClaimPayload(String quest, Map<String, String> picks) implements CustomPacketPayload {

    public static final Type<ClaimPayload> TYPE = new Type<>(Constants.id("claim"));
    public static final StreamCodec<ByteBuf, ClaimPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ClaimPayload::quest,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8), ClaimPayload::picks,
            ClaimPayload::new);

    @Override
    public Type<ClaimPayload> type() {
        return TYPE;
    }
}
