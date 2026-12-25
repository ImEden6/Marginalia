package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mervyn.marginalia.platform.Services;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import java.util.List;
import java.util.Optional;

public record FluidObjective(OneOrTag<Fluid> fluid, int amount, Optional<Line> label, Optional<Item> icon) implements TrackedObjective {

    private static final Codec<OneOrTag<Fluid>> FLUID = OneOrTag.codec("fluid", BuiltInRegistries.FLUID).validate(fluid ->
            fluid.one().filter(one -> !one.defaultFluidState().isSource()).isEmpty()
                    ? DataResult.success(fluid)
                    : DataResult.error(() -> fluid.id() + " can't be carried in a bucket or tank"));

    public static final MapCodec<FluidObjective> CODEC = RecordCodecBuilder.<FluidObjective>mapCodec(instance -> instance.group(
            FLUID.fieldOf("fluid").forGetter(FluidObjective::fluid),
            ExtraCodecs.POSITIVE_INT.fieldOf("amount").forGetter(FluidObjective::amount),
            BookCodecs.LINE.optionalFieldOf("label").forGetter(FluidObjective::label),
            BookCodecs.ICON.forGetter(FluidObjective::icon)
    ).apply(instance, FluidObjective::new)).validate(objective -> objective.label.isEmpty() && objective.fluid.one().isEmpty()
            ? DataResult.error(() -> "a fluid tag needs a label")
            : DataResult.success(objective));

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
        return soFar >= amount ? soFar : soFar + Services.TRANSFER.drainFluid(player, fluid::matches, amount - soFar);
    }

    @Override
    public Optional<String> problem(MinecraftServer server) {
        return fluid.problem();
    }

    @Override
    public boolean drainsBlocks() {
        return true;
    }

    @Override
    public int drain(Touch block, int soFar) {
        return soFar + Services.TRANSFER.drainFluid(block, fluid::matches, amount - soFar);
    }

    @Override
    public Component name() {
        return fluid.one().map(Services.TRANSFER::fluidName).orElse(Component.empty());
    }

    @Override
    public List<ItemStack> pictures() {
        return icon.or(() -> fluid.one().map(Fluid::getBucket)).map(ItemStack::new).filter(stack -> !stack.isEmpty()).stream().toList();
    }

    @Override
    public Component amount(int count) {
        return Component.translatable("marginalia.count.fluid", count, amount);
    }

    @Override
    public Optional<Component> howToHandIn() {
        return Optional.of(Component.translatable("marginalia.how.fluid"));
    }

    @Override
    public Component status(int count) {
        return handIn(amount(count), count);
    }
}
