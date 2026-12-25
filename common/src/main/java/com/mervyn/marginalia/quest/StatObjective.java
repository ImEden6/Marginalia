package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

public record StatObjective(Stat<?> stat, int count, boolean countEarlier, Optional<Line> label, Optional<Item> icon) implements TrackedObjective {

    private record Named(Identifier type, Identifier of) {

        DataResult<Stat<?>> find() {
            return BuiltInRegistries.STAT_TYPE.getOptional(type)
                    .<DataResult<Stat<?>>>map(this::find)
                    .orElseGet(() -> DataResult.error(() -> "no kind of statistic named " + type));
        }

        private <T> DataResult<Stat<?>> find(StatType<T> type) {
            Registry<T> values = type.getRegistry();
            return values.containsKey(of)
                    ? DataResult.success(type.get(values.getValue(of)))
                    : DataResult.error(() -> "statistic " + this.type + " has nothing named " + of);
        }
    }

    private static final MapCodec<Stat<?>> STAT = RecordCodecBuilder.<Named>mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("stat").forGetter(Named::type),
            Identifier.CODEC.fieldOf("of").forGetter(Named::of)
    ).apply(instance, Named::new)).flatXmap(Named::find, stat -> DataResult.error(() -> "statistics are only read, never written"));

    public static final MapCodec<StatObjective> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            STAT.forGetter(StatObjective::stat),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(StatObjective::count),
            Codec.BOOL.optionalFieldOf("count_earlier", false).forGetter(StatObjective::countEarlier),
            BookCodecs.LINE.optionalFieldOf("label").forGetter(StatObjective::label),
            BookCodecs.ICON.forGetter(StatObjective::icon)
    ).apply(instance, StatObjective::new));

    @Override
    public List<ItemStack> pictures() {
        return icon.or(() -> stat.getValue() instanceof ItemLike item ? Optional.of(item.asItem()) : Optional.empty())
                .map(ItemStack::new)
                .filter(stack -> !stack.isEmpty())
                .stream().toList();
    }

    @Override
    public OptionalInt start(ServerPlayer player) {
        return OptionalInt.of(countEarlier ? 0 : player.getStats().getValue(stat));
    }

    @Override
    public boolean countsWhileLocked() {
        return true;
    }

    @Override
    public boolean staysDone() {
        return countEarlier;
    }

    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        return Math.clamp(player.getStats().getValue(stat) - start, 0, count);
    }

    @Override
    public Component name() {
        if (stat.getType() == Stats.CUSTOM) {
            return Component.translatable("stat." + stat.getValue().toString().replace(':', '.'));
        }
        if (stat.getValue() instanceof EntityType<?> entity && (stat.getType() == Stats.ENTITY_KILLED || stat.getType() == Stats.ENTITY_KILLED_BY)) {
            return Component.translatable(stat.getType() == Stats.ENTITY_KILLED ? "marginalia.stat.kill" : "marginalia.stat.killed_by", entity.getDescription());
        }
        return Component.translatable("marginalia.stat", stat.getType().getDisplayName(), switch (stat.getValue()) {
            case ItemLike item -> new ItemStack(item).getHoverName();
            case EntityType<?> entity -> entity.getDescription();
            default -> Component.literal(stat.getValue().toString());
        });
    }

    @Override
    public Component status(int count) {
        return Component.translatable("marginalia.count", shorten(stat.format(count)), shorten(stat.format(this.count)));
    }

    private static String shorten(String amount) {
        return amount.replaceAll("([.,]\\d)\\d\\b", "$1").replaceAll("[.,]0\\b(?!\\d)", "");
    }
}
