package com.mervyn.marginalia.network;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.QuestProgress;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public record ProgressPayload(Map<String, QuestProgress> quests, boolean everything) implements CustomPacketPayload {

    public static final Type<ProgressPayload> TYPE = new Type<>(Constants.id("progress"));

    private static final StreamCodec<ByteBuf, QuestProgress> PROGRESS = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), QuestProgress::counts,
            ByteBufCodecs.BOOL, QuestProgress::complete,
            ByteBufCodecs.collection(HashSet::new, ByteBufCodecs.STRING_UTF8), progress -> new HashSet<>(progress.claimed()),
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.STRING_UTF8), progress -> new HashMap<>(progress.picks()),
            ByteBufCodecs.VAR_INT, QuestProgress::times,
            ByteBufCodecs.VAR_LONG, QuestProgress::finishedAt,
            (counts, complete, claimed, picks, times, finishedAt) -> new QuestProgress(counts, Map.of(), complete, claimed, picks, Set.of(), times, finishedAt));

    public static final StreamCodec<ByteBuf, ProgressPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, PROGRESS), ProgressPayload::quests,
            ByteBufCodecs.BOOL, ProgressPayload::everything,
            ProgressPayload::new);

    @Override
    public Type<ProgressPayload> type() {
        return TYPE;
    }
}
