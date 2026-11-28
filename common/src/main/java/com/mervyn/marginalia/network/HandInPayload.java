package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record HandInPayload(String quest, String objective) implements CustomPacketPayload {

    public static final Type<HandInPayload> TYPE = new Type<>(Constants.id("hand_in"));
    public static final StreamCodec<ByteBuf, HandInPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, HandInPayload::quest,
            ByteBufCodecs.STRING_UTF8, HandInPayload::objective,
            HandInPayload::new);

    @Override
    public Type<HandInPayload> type() {
        return TYPE;
    }
}
