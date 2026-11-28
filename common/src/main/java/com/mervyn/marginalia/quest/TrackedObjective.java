package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Objective;
import net.minecraft.server.level.ServerPlayer;

public interface TrackedObjective extends Objective {

    int measure(ServerPlayer player, int soFar);

    int handIn(ServerPlayer player, int soFar);
}
