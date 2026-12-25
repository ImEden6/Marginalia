package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Objective;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

public interface TrackedObjective extends Objective {

    int measure(ServerPlayer player, int start, int soFar);

    default OptionalInt start(ServerPlayer player) {
        return OptionalInt.empty();
    }

    default boolean countsWhileLocked() {
        return false;
    }

    default int click(ServerPlayer player, int soFar) {
        return soFar;
    }

    default boolean drainsBlocks() {
        return false;
    }

    default int drain(Touch block, int soFar) {
        return soFar;
    }

    default boolean staysDone() {
        return false;
    }

    default Optional<String> problem(MinecraftServer server) {
        return Optional.empty();
    }

    Optional<Line> label();

    default Component name() {
        return Component.empty();
    }

    default List<ItemStack> pictures() {
        return List.of();
    }

    default boolean wantsPictured() {
        return false;
    }

    default Component amount(int count) {
        return Component.translatable("marginalia.count", count, count());
    }

    default Component status(int count) {
        return count() == 1 ? Component.empty() : amount(count);
    }

    default Optional<Component> howToHandIn() {
        return Optional.empty();
    }

    default Component nothingToHandIn() {
        return Component.translatable("marginalia.nothing");
    }

    default Component handIn(Component amount, int count) {
        return count < count() ? Component.translatable("marginalia.hand_in.amount", amount) : amount;
    }
}
