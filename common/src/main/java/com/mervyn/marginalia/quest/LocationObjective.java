package com.mervyn.marginalia.quest;

import com.google.gson.JsonElement;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.criterion.LocationPredicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public class LocationObjective implements TrackedObjective {

    public static final MapCodec<LocationObjective> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.JSON.fieldOf("location").forGetter(objective -> objective.location),
            BookCodecs.LINE.fieldOf("label").forGetter(objective -> objective.label),
            BookCodecs.ICON.forGetter(objective -> objective.icon)
    ).apply(instance, LocationObjective::new));

    private final JsonElement location;
    private final Line label;
    private final Optional<Item> icon;
    private Optional<LocationPredicate> predicate;

    private LocationObjective(JsonElement location, Line label, Optional<Item> icon) {
        this.location = location;
        this.label = label;
        this.icon = icon;
    }

    @Override
    public int count() {
        return 1;
    }

    // Biomes and structures only exist once a world is loaded, so the predicate can't be read together with the rest of the file.
    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        if (predicate == null) {
            predicate = LocationPredicate.CODEC.parse(player.registryAccess().createSerializationContext(JsonOps.INSTANCE), location)
                    .resultOrPartial(error -> Constants.LOG.error("Quest book problem: can't use the location {}: {}", location, error));
        }
        boolean there = predicate.isPresent() && predicate.get().matches(player.level(), player.getX(), player.getY(), player.getZ());
        return there ? 1 : soFar;
    }

    @Override
    public Optional<Line> label() {
        return Optional.of(label);
    }

    @Override
    public List<ItemStack> pictures() {
        return icon.map(ItemStack::new).stream().toList();
    }
}
