package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;

public record ChoiceReward(Map<String, GivenReward> options, Optional<Line> label) implements GivenReward {

    @Override
    public void give(ServerPlayer player, String pick) {
        options.get(pick).give(player, "");
    }

    @Override
    public boolean accepts(String pick) {
        return options.containsKey(pick);
    }

    @Override
    public Optional<String> problem(MinecraftServer server) {
        return options.values().stream().flatMap(option -> option.problem(server).stream()).findFirst();
    }

    @Override
    public ItemStack picture() {
        return options.values().iterator().next().picture();
    }

    @Override
    public Optional<Component> describe() {
        return Optional.of(label.map(GivenReward::text).orElseGet(() -> Component.translatable("marginalia.reward.choice")));
    }
}
