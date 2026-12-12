package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record AskToEditPayload() implements CustomPacketPayload {

    public static final Type<AskToEditPayload> TYPE = new Type<>(Constants.id("ask_to_edit"));
    public static final StreamCodec<ByteBuf, AskToEditPayload> CODEC = StreamCodec.unit(new AskToEditPayload());

    @Override
    public Type<AskToEditPayload> type() {
        return TYPE;
    }
}
