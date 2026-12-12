package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SavedPayload(boolean worked, Component message) implements CustomPacketPayload {

    public static final Type<SavedPayload> TYPE = new Type<>(Constants.id("saved"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SavedPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SavedPayload::worked,
            ComponentSerialization.STREAM_CODEC, SavedPayload::message,
            SavedPayload::new);

    @Override
    public Type<SavedPayload> type() {
        return TYPE;
    }
}
