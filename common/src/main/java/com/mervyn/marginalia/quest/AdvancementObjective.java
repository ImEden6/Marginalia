package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public record AdvancementObjective(Identifier advancement, Optional<Line> label, Optional<Item> icon) implements TrackedObjective {

    public static final MapCodec<AdvancementObjective> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("advancement").forGetter(AdvancementObjective::advancement),
            BookCodecs.LINE.fieldOf("label").forGetter(objective -> objective.label.orElseThrow()),
            BookCodecs.ICON.forGetter(AdvancementObjective::icon)
    ).apply(instance, (advancement, label, icon) -> new AdvancementObjective(advancement, Optional.of(label), icon)));

    @Override
    public int count() {
        return 1;
    }

    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(advancement);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone() ? 1 : 0;
    }

    @Override
    public boolean staysDone() {
        return true;
    }

    @Override
    public Optional<String> problem(MinecraftServer server) {
        return server.getAdvancements().get(advancement) == null ? Optional.of("asks for the advancement " + advancement + ", which does not exist") : Optional.empty();
    }

    @Override
    public List<ItemStack> pictures() {
        return icon.map(ItemStack::new).stream().toList();
    }
}
