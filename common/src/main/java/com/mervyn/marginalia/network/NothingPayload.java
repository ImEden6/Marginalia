package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record NothingPayload(String quest, String objective) implements CustomPacketPayload {

    public static final Type<NothingPayload> TYPE = new Type<>(Constants.id("nothing"));
    public static final StreamCodec<ByteBuf, NothingPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, NothingPayload::quest,
            ByteBufCodecs.STRING_UTF8, NothingPayload::objective,
            NothingPayload::new);

    @Override
    public Type<NothingPayload> type() {
        return TYPE;
    }
}
