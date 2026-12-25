package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;

import java.util.List;
import java.util.Optional;

public record LookObjective(Optional<OneOrTag<Block>> block, Optional<OneOrTag<EntityType<?>>> entity, Optional<Float> distance, Optional<Line> label,
                            Optional<Item> icon) implements TrackedObjective {

    private static final Codec<OneOrTag<Block>> BLOCK = OneOrTag.codec("block", BuiltInRegistries.BLOCK).validate(block ->
            block.one().filter(LiquidBlock.class::isInstance).isEmpty()
                    ? DataResult.success(block)
                    : DataResult.error(() -> "players look straight through " + block.id() + ", so it can't be looked at"));

    public static final MapCodec<LookObjective> CODEC = RecordCodecBuilder.<LookObjective>mapCodec(instance -> instance.group(
            BLOCK.optionalFieldOf("block").forGetter(LookObjective::block),
            OneOrTag.codec("entity", BuiltInRegistries.ENTITY_TYPE).optionalFieldOf("entity").forGetter(LookObjective::entity),
            ExtraCodecs.POSITIVE_FLOAT.optionalFieldOf("distance").forGetter(LookObjective::distance),
            BookCodecs.LINE.optionalFieldOf("label").forGetter(LookObjective::label),
            BookCodecs.ICON.forGetter(LookObjective::icon)
    ).apply(instance, LookObjective::new)).validate(look -> look.block.isPresent() == look.entity.isPresent()
            ? DataResult.error(() -> "something to look at needs either a block or an entity")
            : look.label.isEmpty() && look.target().isEmpty()
            ? DataResult.error(() -> "looking at a tag needs a label")
            : DataResult.success(look));

    private Optional<Component> target() {
        return block.flatMap(OneOrTag::one).<Component>map(Block::getName).or(() -> entity.flatMap(OneOrTag::one).map(EntityType::getDescription));
    }

    double reach(ServerPlayer player) {
        return distance.map(Float::doubleValue).orElseGet(player::blockInteractionRange);
    }

    @Override
    public int count() {
        return 1;
    }

    @Override
    public boolean countsWhileLocked() {
        return true;
    }

    @Override
    public Optional<String> problem(MinecraftServer server) {
        return block.flatMap(OneOrTag::problem).or(() -> entity.flatMap(OneOrTag::problem));
    }

    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        return soFar == 1 || isSeen(Sight.of(player), reach(player)) ? 1 : 0;
    }

    private boolean isSeen(Sight sight, double reach) {
        return sight.distance() <= reach && (block.isPresent()
                ? sight.block().filter(state -> block.get().matches(state.getBlock())).isPresent()
                : sight.entity().filter(seen -> entity.get().matches(seen)).isPresent());
    }

    @Override
    public Component name() {
        return target().<Component>map(target -> Component.translatable("marginalia.look_at", target)).orElse(Component.empty());
    }

    @Override
    public List<ItemStack> pictures() {
        return block.flatMap(OneOrTag::one).map(Block::asItem).map(ItemStack::new)
                .or(() -> entity.flatMap(OneOrTag::one).flatMap(SpawnEggItem::byId).map(Holder::value).map(ItemStack::new))
                .filter(stack -> !stack.isEmpty())
                .or(() -> icon.map(ItemStack::new))
                .stream().toList();
    }
}
