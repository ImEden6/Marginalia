package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

public record ItemObjective(ExtraCodecs.TagOrElementLocation item, int count, boolean consume, Optional<Line> label) implements TrackedObjective {

    private static final Codec<ExtraCodecs.TagOrElementLocation> ITEM = ExtraCodecs.TAG_OR_ELEMENT_ID.validate(item ->
            item.tag() || BuiltInRegistries.ITEM.getValue(item.id()) != Items.AIR
                    ? DataResult.success(item)
                    : DataResult.error(() -> "no item named " + item.id()));

    public static final MapCodec<ItemObjective> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ITEM.fieldOf("item").forGetter(ItemObjective::item),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(ItemObjective::count),
            Codec.BOOL.optionalFieldOf("consume", false).forGetter(ItemObjective::consume),
            BookCodecs.LINE.optionalFieldOf("label").forGetter(ItemObjective::label)
    ).apply(instance, ItemObjective::new));

    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        return consume ? soFar : Math.min(count, Pockets.count(player, this::matches));
    }

    @Override
    public boolean isClickable() {
        return consume;
    }

    @Override
    public int click(ServerPlayer player, int soFar) {
        if (!consume || soFar >= count) {
            return soFar;
        }
        return soFar + Pockets.take(player, this::matches, count - soFar);
    }

    @Override
    public boolean staysDone() {
        return !consume;
    }

    @Override
    public Optional<String> problem(MinecraftServer server) {
        return item.tag() ? new OneOrTag<>(BuiltInRegistries.ITEM, item).problem() : Optional.empty();
    }

    @Override
    public Optional<Component> howToHandIn() {
        return Optional.of(Component.translatable("marginalia.how.item"));
    }

    @Override
    public Component nothingToHandIn() {
        return Component.translatable("marginalia.nothing.item");
    }

    @Override
    public Component status(int count) {
        return consume && count < this.count
                ? Component.translatable("marginalia.hand_in", count, this.count)
                : TrackedObjective.super.status(count);
    }

    public boolean matches(ItemStack stack) {
        return item.tag() ? stack.is(TagKey.create(Registries.ITEM, item.id())) : stack.is(BuiltInRegistries.ITEM.getValue(item.id()));
    }

    @Override
    public boolean wantsPictured() {
        return true;
    }

    @Override
    public List<ItemStack> pictures() {
        if (!item.tag()) {
            return List.of(new ItemStack(BuiltInRegistries.ITEM.getValue(item.id())));
        }
        return StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, item.id())).spliterator(), false)
                .map(ItemStack::new)
                .toList();
    }
}
