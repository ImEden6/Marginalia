package com.mervyn.marginalia.client;

import com.google.gson.JsonParser;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Pencil;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.DyeColor;

import java.io.Reader;
import java.util.Map;

public record Ink(int text, int faded, int faint, int link, int done, Pencil pencil, Map<DyeColor, Integer> dyes) {

    public static final Identifier FILE = Constants.id("book_colours.json");

    private static final Codec<Integer> COLOUR = ExtraCodecs.STRING_RGB_COLOR;
    private static final Codec<Pencil> PENCIL = RecordCodecBuilder.create(instance -> instance.group(
            COLOUR.fieldOf("dark").forGetter(Pencil::dark),
            COLOUR.fieldOf("soft").forGetter(Pencil::soft),
            COLOUR.fieldOf("light").forGetter(Pencil::light)
    ).apply(instance, Pencil::new));
    private static final Codec<Ink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            COLOUR.fieldOf("text").forGetter(Ink::text),
            COLOUR.fieldOf("faded").forGetter(Ink::faded),
            COLOUR.fieldOf("faint").forGetter(Ink::faint),
            COLOUR.fieldOf("link").forGetter(Ink::link),
            COLOUR.fieldOf("done").forGetter(Ink::done),
            PENCIL.fieldOf("pencil").forGetter(Ink::pencil),
            Codec.unboundedMap(DyeColor.CODEC, COLOUR).validate(dyes -> dyes.size() == DyeColor.values().length
                    ? DataResult.success(dyes)
                    : DataResult.error(() -> "dyes needs all " + DyeColor.values().length + " colours")).fieldOf("dyes").forGetter(Ink::dyes)
    ).apply(instance, Ink::new));

    private static Ink ink;

    public static Ink ink() {
        return ink;
    }

    public static ResourceManagerReloadListener loader() {
        return Ink::load;
    }

    private static void load(ResourceManager manager) {
        LiveSketch.forget();
        for (Resource file : manager.getResourceStack(FILE).reversed()) {
            try (Reader reader = file.openAsReader()) {
                ink = CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
                return;
            } catch (Exception e) {
                Constants.LOG.error("Could not read {} from {}: {}", FILE, file.sourcePackId(), e.getMessage());
            }
        }
    }

    public int dyed(String dye) {
        return dyes.get(DyeColor.byName(dye, DyeColor.WHITE));
    }
}
