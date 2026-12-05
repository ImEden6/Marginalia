package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record ClickPayload(String quest, String objective) implements CustomPacketPayload {

    public static final Type<ClickPayload> TYPE = new Type<>(Constants.id("click"));
    public static final StreamCodec<ByteBuf, ClickPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ClickPayload::quest,
            ByteBufCodecs.STRING_UTF8, ClickPayload::objective,
            ClickPayload::new);

    @Override
    public Type<ClickPayload> type() {
        return TYPE;
    }
}
