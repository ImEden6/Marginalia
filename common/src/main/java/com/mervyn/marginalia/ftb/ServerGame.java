package com.mervyn.marginalia.ftb;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Line;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LiquidBlock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

class ServerGame implements Game {

    private final MinecraftServer server;
    private final Map<String, String> packTexts = new HashMap<>();

    ServerGame(MinecraftServer server, Path gameFolder) throws IOException {
        this.server = server;
        Path scripted = gameFolder.resolve("kubejs/assets");
        if (Files.isDirectory(scripted)) {
            List<Path> found;
            try (Stream<Path> files = Files.walk(scripted)) {
                found = files.filter(file -> file.endsWith("lang/en_us.json")).toList();
            }
            found.forEach(this::readTexts);
        }
    }

    private void readTexts(Path file) {
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            json.keySet().forEach(key -> packTexts.put(key, LooseJson.string(json, key)));
        } catch (IOException | RuntimeException e) {
            Constants.LOG.warn("Could not read {} for the quest import: {}", file, e.getMessage());
        }
    }

    @Override
    public boolean has(Kind kind, String id) {
        boolean tag = id.startsWith("#");
        Identifier name = Identifier.tryParse(tag ? id.substring(1) : id);
        if (name == null || name.getPath().isEmpty()) {
            return false;
        }
        return switch (kind) {
            case ITEM -> has(Registries.ITEM, name, tag);
            case ENTITY -> has(Registries.ENTITY_TYPE, name, tag);
            case BLOCK -> has(Registries.BLOCK, name, tag) && !(BuiltInRegistries.BLOCK.getValue(name) instanceof LiquidBlock);
            case FLUID -> has(Registries.FLUID, name, tag) && (tag || BuiltInRegistries.FLUID.getValue(name).defaultFluidState().isSource());
            case STATISTIC -> !tag && BuiltInRegistries.CUSTOM_STAT.containsKey(name);
            case BIOME -> has(Registries.BIOME, name, tag);
            case STRUCTURE -> has(Registries.STRUCTURE, name, tag);
            case DIMENSION -> !tag && server.getLevel(ResourceKey.create(Registries.DIMENSION, name)) != null;
            case ADVANCEMENT -> !tag && server.getAdvancements().get(name) != null;
        };
    }

    private <T> boolean has(ResourceKey<Registry<T>> registry, Identifier name, boolean tag) {
        Registry<T> values = server.registryAccess().lookupOrThrow(registry);
        return tag ? values.get(TagKey.create(registry, name)).isPresent() : values.containsKey(name);
    }

    @Override
    public Line name(Kind kind, String id) {
        Identifier name = has(kind, id) && !id.startsWith("#") ? Identifier.parse(id) : null;
        String key = name == null ? "" : switch (kind) {
            case ITEM -> BuiltInRegistries.ITEM.getValue(name).getDescriptionId();
            case ENTITY -> BuiltInRegistries.ENTITY_TYPE.getValue(name).getDescriptionId();
            case BLOCK -> BuiltInRegistries.BLOCK.getValue(name).getDescriptionId();
            case FLUID -> name.toLanguageKey("block");
            case STATISTIC -> name.toLanguageKey("stat");
            case BIOME -> name.toLanguageKey("biome");
            default -> "";
        };
        if (translate(key) != null) {
            return new Line(key, true);
        }
        AdvancementHolder advancement = name != null && kind == Kind.ADVANCEMENT ? server.getAdvancements().get(name) : null;
        return new Line(advancement == null ? Game.readable(id)
                : advancement.value().display().map(DisplayInfo::getTitle).map(title -> title.getString()).orElse(Game.readable(id)), false);
    }

    @Override
    public List<String> shownNames(String item) {
        if (!item.startsWith("#")) {
            return List.of(shownName(BuiltInRegistries.ITEM.getValue(Identifier.parse(item))));
        }
        return BuiltInRegistries.ITEM.get(TagKey.create(Registries.ITEM, Identifier.parse(item.substring(1)))).stream()
                .flatMap(tag -> tag.stream()).map(found -> shownName(found.value())).toList();
    }

    private String shownName(Item item) {
        String key = item.getDescriptionId();
        if (packTexts.containsKey(key) || !Language.getInstance().has(key)) {
            return plain(name(Kind.ITEM, BuiltInRegistries.ITEM.getKey(item).toString()));
        }
        return new ItemStack(item).getHoverName().getString();
    }

    @Override
    public String translate(String key) {
        return packTexts.getOrDefault(key, Language.getInstance().has(key) ? Language.getInstance().getOrDefault(key) : null);
    }
}
