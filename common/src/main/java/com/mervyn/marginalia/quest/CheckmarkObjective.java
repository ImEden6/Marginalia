package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

public record CheckmarkObjective(Optional<Line> label) implements TrackedObjective {

    public static final MapCodec<CheckmarkObjective> CODEC = BookCodecs.LINE.fieldOf("label")
            .xmap(label -> new CheckmarkObjective(Optional.of(label)), objective -> objective.label.orElseThrow());

    @Override
    public int count() {
        return 1;
    }

    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        return soFar;
    }

    @Override
    public boolean isClickable() {
        return true;
    }

    @Override
    public int click(ServerPlayer player, int soFar) {
        return 1;
    }
}
