package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record MayEditPayload() implements CustomPacketPayload {

    public static final Type<MayEditPayload> TYPE = new Type<>(Constants.id("may_edit"));
    public static final StreamCodec<ByteBuf, MayEditPayload> CODEC = StreamCodec.unit(new MayEditPayload());

    @Override
    public Type<MayEditPayload> type() {
        return TYPE;
    }
}
