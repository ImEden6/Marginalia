package com.mervyn.marginalia.quest;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

public record ExperienceReward(int points, int levels) implements GivenReward {

    public static final MapCodec<ExperienceReward> CODEC = RecordCodecBuilder.<ExperienceReward>mapCodec(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("points", 0).forGetter(ExperienceReward::points),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("levels", 0).forGetter(ExperienceReward::levels)
    ).apply(instance, ExperienceReward::new)).validate(reward -> reward.points + reward.levels > 0
            ? DataResult.success(reward)
            : DataResult.error(() -> "an experience reward needs points or levels"));

    @Override
    public void give(ServerPlayer player, String pick) {
        player.giveExperiencePoints(points);
        player.giveExperienceLevels(levels);
    }

    @Override
    public ItemStack picture() {
        return new ItemStack(Items.EXPERIENCE_BOTTLE);
    }

    @Override
    public Optional<Component> describe() {
        return Optional.of(points == 0 ? Component.translatable("marginalia.reward.levels", levels)
                : levels == 0 ? Component.translatable("marginalia.reward.points", points)
                : Component.translatable("marginalia.reward.levels_and_points", levels, points));
    }
}
