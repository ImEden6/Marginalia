package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Reward;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public interface GivenReward extends Reward {

    void give(ServerPlayer player, String pick);

    default boolean accepts(String pick) {
        return true;
    }

    default Optional<String> problem(MinecraftServer server) {
        return Optional.empty();
    }

    ItemStack picture();

    default Optional<Component> describe() {
        return Optional.empty();
    }

    static Component text(Line line) {
        return line.translate() ? Component.translatable(line.text()) : Component.literal(line.text());
    }
}
