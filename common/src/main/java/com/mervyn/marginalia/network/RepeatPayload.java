package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RepeatPayload(String quest) implements CustomPacketPayload {

    public static final Type<RepeatPayload> TYPE = new Type<>(Constants.id("repeat"));
    public static final StreamCodec<ByteBuf, RepeatPayload> CODEC = ByteBufCodecs.STRING_UTF8.map(RepeatPayload::new, RepeatPayload::quest);

    @Override
    public Type<RepeatPayload> type() {
        return TYPE;
    }
}
