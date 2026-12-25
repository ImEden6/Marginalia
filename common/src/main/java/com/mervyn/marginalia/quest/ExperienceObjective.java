package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Experience;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public record ExperienceObjective(Optional<Integer> levels, Optional<Integer> points, boolean consume, Optional<Line> label, Optional<Item> icon) implements TrackedObjective {

    public static final MapCodec<ExperienceObjective> CODEC = RecordCodecBuilder.<ExperienceObjective>mapCodec(instance -> instance.group(
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("levels").forGetter(ExperienceObjective::levels),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("points").forGetter(ExperienceObjective::points),
            Codec.BOOL.optionalFieldOf("consume", false).forGetter(ExperienceObjective::consume),
            BookCodecs.LINE.optionalFieldOf("label").forGetter(ExperienceObjective::label),
            BookCodecs.ICON.forGetter(ExperienceObjective::icon)
    ).apply(instance, ExperienceObjective::new)).validate(objective -> objective.levels.isPresent() != objective.points.isPresent()
            ? DataResult.success(objective)
            : DataResult.error(() -> "an experience objective needs either levels or points"));

    @Override
    public int count() {
        return levels.or(() -> points).orElseThrow();
    }

    private int held(ServerPlayer player, int most) {
        return levels.isPresent() ? Math.min(most, player.experienceLevel) : Experience.of(player.experienceLevel, player.experienceProgress).worth(most);
    }

    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        return consume ? soFar : held(player, count());
    }

    @Override
    public boolean isClickable() {
        return consume;
    }

    @Override
    public int click(ServerPlayer player, int soFar) {
        if (!consume || soFar >= count()) {
            return soFar;
        }
        int taken = held(player, count() - soFar);
        if (levels.isPresent()) {
            player.setExperienceLevels(player.experienceLevel - taken);
        } else {
            Experience left = Experience.of(player.experienceLevel, player.experienceProgress).without(taken);
            player.setExperienceLevels(left.level());
            player.setExperiencePoints(left.points());
        }
        return soFar + taken;
    }

    @Override
    public boolean staysDone() {
        return !consume;
    }

    @Override
    public Optional<Component> howToHandIn() {
        return Optional.of(Component.translatable("marginalia.how.experience"));
    }

    @Override
    public Component name() {
        return Component.translatable("marginalia.experience");
    }

    @Override
    public List<ItemStack> pictures() {
        return icon.map(ItemStack::new).stream().toList();
    }

    @Override
    public Component amount(int count) {
        return Component.translatable(levels.isPresent() ? "marginalia.count.levels" : "marginalia.count.points", count, count());
    }

    @Override
    public Component status(int count) {
        return consume ? handIn(amount(count), count) : amount(count);
    }
}
