package com.mervyn.marginalia.data;

import com.google.gson.JsonObject;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Widget;
import com.mervyn.marginalia.quest.GivenReward;
import com.mervyn.marginalia.quest.ItemObjective;
import com.mervyn.marginalia.quest.ItemReward;
import com.mervyn.marginalia.quest.TrackedObjective;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class BookCodecs {

    public static final Codec<Line> LINE = Codec.either(Codec.STRING, Codec.STRING.fieldOf("translate").codec()).xmap(
            either -> either.map(text -> new Line(text, false), key -> new Line(key, true)),
            line -> line.translate() ? Either.right(line.text()) : Either.left(line.text()));

    private static final Codec<String> ID = Identifier.CODEC.xmap(Identifier::toString, Identifier::parse);

    private static final Map<String, MapCodec<? extends Widget>> WIDGETS = Map.of(
            "heading", LINE.fieldOf("text").xmap(Widget.Heading::new, Widget.Heading::text),
            "text", LINE.fieldOf("text").xmap(Widget.Text::new, Widget.Text::text),
            "image", RecordCodecBuilder.<Widget.Image>mapCodec(instance -> instance.group(
                    ID.fieldOf("texture").forGetter(Widget.Image::texture),
                    ExtraCodecs.POSITIVE_INT.fieldOf("width").forGetter(Widget.Image::width),
                    ExtraCodecs.POSITIVE_INT.fieldOf("height").forGetter(Widget.Image::height),
                    LINE.optionalFieldOf("caption").forGetter(Widget.Image::caption)
            ).apply(instance, Widget.Image::new)),
            "quest", Codec.STRING.fieldOf("quest").xmap(Widget.QuestEntry::new, Widget.QuestEntry::quest));

    private static final Map<String, MapCodec<? extends TrackedObjective>> OBJECTIVES = Map.of("marginalia:item", ItemObjective.CODEC);

    private static final Map<String, MapCodec<? extends GivenReward>> REWARDS = Map.of("marginalia:item", ItemReward.CODEC);

    private static final Codec<Quest> QUEST = RecordCodecBuilder.create(instance -> instance.group(
            LINE.fieldOf("title").forGetter(Quest::title),
            Codec.unboundedMap(Codec.STRING, byType("objective", OBJECTIVES)).fieldOf("objectives").forGetter(quest -> cast(quest.objectives())),
            Codec.unboundedMap(Codec.STRING, byType("reward", REWARDS)).optionalFieldOf("rewards", Map.of()).forGetter(quest -> cast(quest.rewards()))
    ).apply(instance, (title, objectives, rewards) -> new Quest(title, cast(objectives), cast(rewards))));

    private static final Codec<List<Widget>> PAGE = byType("widget", WIDGETS).listOf();

    private static final Codec<Spread> SPREAD = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(Spread::id),
            PAGE.optionalFieldOf("left", List.of()).forGetter(Spread::left),
            PAGE.optionalFieldOf("right", List.of()).forGetter(Spread::right)
    ).apply(instance, Spread::new));

    private static final Codec<Book> BOOK = RecordCodecBuilder.create(instance -> instance.group(
            LINE.fieldOf("title").forGetter(Book::title),
            ID.listOf().fieldOf("chapters").forGetter(Book::chapters)
    ).apply(instance, Book::new));

    private static final Codec<Chapter> CHAPTER = RecordCodecBuilder.create(instance -> instance.group(
            LINE.fieldOf("title").forGetter(Chapter::title),
            ID.optionalFieldOf("icon", "minecraft:paper").forGetter(Chapter::icon),
            Codec.unboundedMap(Codec.STRING, QUEST).optionalFieldOf("quests", Map.of()).forGetter(Chapter::quests),
            SPREAD.listOf().fieldOf("spreads").forGetter(Chapter::spreads)
    ).apply(instance, Chapter::new));

    public static Book book(JsonObject json) {
        return BOOK.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    public static Chapter chapter(JsonObject json) {
        return CHAPTER.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    private static <T> Codec<T> byType(String kind, Map<String, MapCodec<? extends T>> types) {
        Function<String, DataResult<? extends MapCodec<? extends T>>> find = type -> types.containsKey(type)
                ? DataResult.success(types.get(type))
                : DataResult.error(() -> "unknown " + kind + " type " + type);
        return Codec.STRING.partialDispatch("type", value -> DataResult.error(() -> kind + "s are only read, never written"), find);
    }

    @SuppressWarnings("unchecked")
    private static <A, B> Map<String, B> cast(Map<String, A> map) {
        return (Map<String, B>) map;
    }
}
