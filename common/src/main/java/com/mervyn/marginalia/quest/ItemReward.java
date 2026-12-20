package com.mervyn.marginalia.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public record ItemReward(Item item, int count) implements GivenReward {

    private static final Codec<Item> ITEM = BuiltInRegistries.ITEM.byNameCodec().validate(item -> item != Items.AIR
            ? DataResult.success(item)
            : DataResult.error(() -> "no item named minecraft:air"));

    public static final MapCodec<ItemReward> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ITEM.fieldOf("item").forGetter(ItemReward::item),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("count", 1).forGetter(ItemReward::count)
    ).apply(instance, ItemReward::new));

    @Override
    public ItemStack picture() {
        return new ItemStack(item, count);
    }

    @Override
    public void give(ServerPlayer player, String pick) {
        int left = count;
        while (left > 0) {
            ItemStack stack = new ItemStack(item);
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            left -= stack.getCount();
            Pockets.give(player, stack);
        }
    }
}
