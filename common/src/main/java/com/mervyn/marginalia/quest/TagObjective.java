package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public record TagObjective(String tag, Optional<Line> label, Optional<Item> icon) implements TrackedObjective {

    public static final MapCodec<TagObjective> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("tag").forGetter(TagObjective::tag),
            BookCodecs.LINE.fieldOf("label").forGetter(objective -> objective.label.orElseThrow()),
            BookCodecs.ICON.forGetter(TagObjective::icon)
    ).apply(instance, (tag, label, icon) -> new TagObjective(tag, Optional.of(label), icon)));

    @Override
    public int count() {
        return 1;
    }

    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        return player.entityTags().contains(tag) ? 1 : 0;
    }

    @Override
    public boolean staysDone() {
        return true;
    }

    @Override
    public List<ItemStack> pictures() {
        return icon.map(ItemStack::new).stream().toList();
    }
}
