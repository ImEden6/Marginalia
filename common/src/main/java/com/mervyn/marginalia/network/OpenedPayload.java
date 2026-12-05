package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record OpenedPayload(int slot) implements CustomPacketPayload {

    public static final Type<OpenedPayload> TYPE = new Type<>(Constants.id("opened"));

    public static final StreamCodec<ByteBuf, OpenedPayload> CODEC = ByteBufCodecs.VAR_INT.map(OpenedPayload::new, OpenedPayload::slot);

    @Override
    public Type<OpenedPayload> type() {
        return TYPE;
    }
}
