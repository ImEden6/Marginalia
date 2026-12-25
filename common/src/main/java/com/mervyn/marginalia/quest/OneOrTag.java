package com.mervyn.marginalia.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.core.Registry;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;

import java.util.Optional;

public record OneOrTag<T>(Registry<T> registry, ExtraCodecs.TagOrElementLocation id) {

    static <T> Codec<OneOrTag<T>> codec(String kind, Registry<T> registry) {
        return ExtraCodecs.TAG_OR_ELEMENT_ID.comapFlatMap(id -> id.tag() || registry.containsKey(id.id())
                ? DataResult.success(new OneOrTag<>(registry, id))
                : DataResult.error(() -> "no " + kind + " named " + id.id()), OneOrTag::id);
    }

    boolean matches(T value) {
        return id.tag() ? registry.wrapAsHolder(value).is(TagKey.create(registry.key(), id.id())) : value == registry.getValue(id.id());
    }

    Optional<String> problem() {
        return id.tag() && !registry.getTagOrEmpty(TagKey.create(registry.key(), id.id())).iterator().hasNext()
                ? Optional.of("asks for " + id + ", but nothing has that tag") : Optional.empty();
    }

    Optional<T> one() {
        return id.tag() ? Optional.empty() : registry.getOptional(id.id());
    }
}
