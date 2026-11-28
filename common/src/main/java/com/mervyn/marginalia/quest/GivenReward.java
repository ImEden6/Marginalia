package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Reward;
import net.minecraft.server.level.ServerPlayer;

public interface GivenReward extends Reward {

    void give(ServerPlayer player);
}
