package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.platform.Services;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public record EnergyObjective(int amount, Optional<Line> label, Optional<Item> icon) implements TrackedObjective {

    public static final MapCodec<EnergyObjective> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(EnergyObjective::amount),
            BookCodecs.LINE.optionalFieldOf("label").forGetter(EnergyObjective::label),
            BookCodecs.ICON.forGetter(EnergyObjective::icon)
    ).apply(instance, EnergyObjective::new));

    @Override
    public int count() {
        return amount;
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
        return soFar >= amount ? soFar : soFar + Services.TRANSFER.drainEnergy(player, amount - soFar);
    }

    @Override
    public Optional<String> problem() {
        return Services.TRANSFER.hasEnergy() ? Optional.empty()
                : Optional.of("asks for energy, but nothing can hold any here. On Fabric that takes a mod that comes with Team Reborn Energy");
    }

    @Override
    public boolean drainsBlocks() {
        return true;
    }

    @Override
    public int drain(Touch block, int soFar) {
        return soFar + Services.TRANSFER.drainEnergy(block, amount - soFar);
    }

    @Override
    public Component name() {
        return Component.translatable("marginalia.energy");
    }

    @Override
    public List<ItemStack> pictures() {
        return icon.map(ItemStack::new).stream().toList();
    }

    @Override
    public Component amount(int count) {
        return Component.translatable("marginalia.count.energy", count, amount, Services.TRANSFER.energyUnit());
    }

    @Override
    public Optional<Component> howToHandIn() {
        return Optional.of(Component.translatable("marginalia.how.energy"));
    }

    @Override
    public Component status(int count) {
        return handIn(amount(count), count);
    }
}
