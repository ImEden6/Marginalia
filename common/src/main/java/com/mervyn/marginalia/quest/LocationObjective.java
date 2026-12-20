package com.mervyn.marginalia.quest;

import com.google.gson.JsonElement;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Objective;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.advancements.criterion.LocationPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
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

    private DataResult<LocationPredicate> parse(HolderLookup.Provider registries) {
        return LocationPredicate.CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE), location);
    }

    private Optional<String> problem(MinecraftServer server) {
        DataResult<LocationPredicate> parsed = parse(server.registryAccess());
        return parsed.error().map(DataResult.Error::message).or(() -> parsed.result().flatMap(LocationPredicate::dimension)
                .filter(dimension -> server.getLevel(dimension) == null).map(dimension -> "there is no dimension " + dimension.identifier()));
    }

    public static List<String> problems(Library library, MinecraftServer server) {
        List<String> problems = new ArrayList<>();
        for (String id : library.questIds()) {
            for (Objective objective : library.quest(id).objectives().values()) {
                if (objective instanceof LocationObjective place) {
                    place.problem(server).ifPresent(problem -> problems.add("quest " + id + " has a location that can't be used: " + problem));
                }
            }
        }
        return problems;
    }

    @Override
    public int count() {
        return 1;
    }

    @Override
    public boolean countsWhileLocked() {
        return true;
    }

    // Biomes and structures only exist once a world is loaded, so the predicate can't be read together with the rest of the file.
    @Override
    public int measure(ServerPlayer player, int start, int soFar) {
        if (soFar == 1) {
            return soFar;
        }
        if (predicate == null) {
            predicate = parse(player.registryAccess())
                    .ifError(error -> Constants.LOG.error("Quest book problem: can't use the location {}: {}", location, error.message())).result();
        }
        boolean there = predicate.isPresent() && predicate.get().matches(player.level(), player.getX(), player.getY(), player.getZ());
        return there ? 1 : 0;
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
