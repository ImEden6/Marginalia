package com.mervyn.marginalia.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;

import java.util.stream.Stream;

public class Suggestions {

    public static Stream<String> items() {
        return BuiltInRegistries.ITEM.keySet().stream().map(Identifier::toString);
    }

    public static Stream<String> itemsAndTags() {
        return namesAndTags(BuiltInRegistries.ITEM);
    }

    public static Stream<String> blocksAndTags() {
        return namesAndTags(BuiltInRegistries.BLOCK);
    }

    public static Stream<String> entitiesAndTags() {
        return namesAndTags(BuiltInRegistries.ENTITY_TYPE);
    }

    public static Stream<String> fluidsAndTags() {
        return Stream.concat(BuiltInRegistries.FLUID.stream().filter(fluid -> fluid.isSource(fluid.defaultFluidState())).map(fluid -> BuiltInRegistries.FLUID.getKey(fluid).toString()),
                tags(BuiltInRegistries.FLUID));
    }

    private static <T> Stream<String> namesAndTags(Registry<T> registry) {
        return Stream.concat(registry.keySet().stream().map(Identifier::toString), tags(registry));
    }

    private static <T> Stream<String> tags(Registry<T> registry) {
        return registry.getTags().map(tag -> "#" + tag.key().location());
    }

    public static Stream<String> mobs() {
        return BuiltInRegistries.ENTITY_TYPE.stream().filter(EntityType::canSummon).map(type -> BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
    }

    public static Stream<String> kindsOfStatistic() {
        return BuiltInRegistries.STAT_TYPE.keySet().stream().map(Identifier::toString);
    }

    public static Stream<String> statistics(String kind) {
        Identifier id = Identifier.tryParse(kind);
        return id == null ? Stream.empty() : BuiltInRegistries.STAT_TYPE.getOptional(id).stream()
                .flatMap(type -> type.getRegistry().keySet().stream()).map(Identifier::toString);
    }

    public static Stream<String> dimensions() {
        return Minecraft.getInstance().getConnection().levels().stream().map(level -> level.identifier().toString());
    }

    public static Stream<String> biomes() {
        return namesAndTags(Minecraft.getInstance().getConnection().registryAccess(), Registries.BIOME);
    }

    public static Stream<String> structures() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? Stream.empty() : namesAndTags(server.registryAccess(), Registries.STRUCTURE);
    }

    public static Stream<String> lootTables() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null ? Stream.empty() : server.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE)
                .listElementIds().map(table -> table.identifier().toString());
    }

    public static Stream<String> advancements() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return server == null
                ? Minecraft.getInstance().getConnection().getAdvancements().getTree().nodes().stream().map(node -> node.holder().id().toString())
                : server.getAdvancements().getAllAdvancements().stream().filter(advancement -> advancement.value().display().isPresent()).map(advancement -> advancement.id().toString());
    }

    private static <T> Stream<String> namesAndTags(HolderLookup.Provider registries, ResourceKey<Registry<T>> registry) {
        HolderLookup.RegistryLookup<T> lookup = registries.lookupOrThrow(registry);
        return Stream.concat(lookup.listElementIds().map(id -> id.identifier().toString()), lookup.listTagIds().map(tag -> "#" + tag.location()));
    }
}
