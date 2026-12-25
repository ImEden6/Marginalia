package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.Optional;

public record LootReward(ResourceKey<LootTable> table, Optional<Line> label, Optional<Item> icon) implements GivenReward {

    public static final MapCodec<LootReward> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("loot_table").forGetter(LootReward::table),
            BookCodecs.LINE.optionalFieldOf("label").forGetter(LootReward::label),
            BookCodecs.ICON.forGetter(LootReward::icon)
    ).apply(instance, LootReward::new));

    @Override
    public void give(ServerPlayer player, String pick) {
        LootParams params = new LootParams.Builder(player.level())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withLuck(player.getLuck())
                .create(LootContextParamSets.ADVANCEMENT_REWARD);
        player.level().getServer().reloadableRegistries().getLootTable(table).getRandomItems(params).forEach(stack -> Pockets.give(player, stack));
    }

    @Override
    public Optional<String> problem(MinecraftServer server) {
        return server.reloadableRegistries().getLootTable(table) == LootTable.EMPTY
                ? Optional.of("gives the loot table " + table.identifier() + ", which does not exist") : Optional.empty();
    }

    @Override
    public ItemStack picture() {
        return new ItemStack(icon.orElse(Items.BUNDLE));
    }

    @Override
    public Optional<Component> describe() {
        return Optional.of(label.map(GivenReward::text).orElseGet(() -> Component.translatable("marginalia.reward.surprise")));
    }
}
