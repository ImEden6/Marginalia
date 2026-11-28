package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ClaimPayload(String quest) implements CustomPacketPayload {

    public static final Type<ClaimPayload> TYPE = new Type<>(Constants.id("claim"));
    public static final StreamCodec<ByteBuf, ClaimPayload> CODEC = ByteBufCodecs.STRING_UTF8.map(ClaimPayload::new, ClaimPayload::quest);

    @Override
    public Type<ClaimPayload> type() {
        return TYPE;
    }
}
