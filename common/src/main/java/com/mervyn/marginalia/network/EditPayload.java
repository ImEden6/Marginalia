package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Edit;
import com.mervyn.marginalia.data.AnnotationCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record EditPayload(int slot, Edit edit) implements CustomPacketPayload {

    public static final Type<EditPayload> TYPE = new Type<>(Constants.id("edit"));

    public static final StreamCodec<ByteBuf, EditPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, EditPayload::slot,
            ByteBufCodecs.fromCodec(AnnotationCodecs.EDIT), EditPayload::edit,
            EditPayload::new);

    @Override
    public Type<EditPayload> type() {
        return TYPE;
    }
}
