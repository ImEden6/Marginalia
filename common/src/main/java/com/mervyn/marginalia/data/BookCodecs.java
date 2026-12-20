package com.mervyn.marginalia.data;

import com.google.gson.JsonObject;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Chapter;
import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Patch;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.core.Widget;
import com.mervyn.marginalia.quest.AdvancementObjective;
import com.mervyn.marginalia.quest.CheckmarkObjective;
import com.mervyn.marginalia.quest.ChoiceReward;
import com.mervyn.marginalia.quest.CommandReward;
import com.mervyn.marginalia.quest.EnergyObjective;
import com.mervyn.marginalia.quest.ExperienceObjective;
import com.mervyn.marginalia.quest.ExperienceReward;
import com.mervyn.marginalia.quest.FluidObjective;
import com.mervyn.marginalia.quest.GivenReward;
import com.mervyn.marginalia.quest.ItemObjective;
import com.mervyn.marginalia.quest.ItemReward;
import com.mervyn.marginalia.quest.LocationObjective;
import com.mervyn.marginalia.quest.LookObjective;
import com.mervyn.marginalia.quest.LootReward;
import com.mervyn.marginalia.quest.StatObjective;
import com.mervyn.marginalia.quest.TagObjective;
import com.mervyn.marginalia.quest.TrackedObjective;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class BookCodecs {

    public static final Codec<Line> LINE = Codec.either(Codec.STRING, Codec.STRING.fieldOf("translate").codec()).xmap(
            either -> either.map(text -> new Line(text, false), key -> new Line(key, true)),
            line -> line.translate() ? Either.right(line.text()) : Either.left(line.text()));

    public static final MapCodec<Optional<Item>> ICON = BuiltInRegistries.ITEM.byNameCodec().optionalFieldOf("icon");

    private static final Codec<String> ID = Identifier.CODEC.xmap(Identifier::toString, Identifier::parse);

    private static final Codec<String> ITEM_ID = ID.validate(id -> BuiltInRegistries.ITEM.getValue(Identifier.parse(id)) != Items.AIR
            ? DataResult.success(id)
            : DataResult.error(() -> "no item named " + id));

    private static final int THREE_QUARTER_VIEW = 35;
    private static final Codec<String> ENTITY_ID = ID.validate(id -> BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(id)).filter(EntityType::canSummon).isPresent()
            ? DataResult.success(id)
            : DataResult.error(() -> "no entity named " + id + " that can be summoned"));

    private static final Codec<String> DYE = DyeColor.CODEC.xmap(DyeColor::getSerializedName, name -> DyeColor.byName(name, null));

    private static final MapCodec<Patch> PATCH = RecordCodecBuilder.<Patch>mapCodec(instance -> instance.group(
            ITEM_ID.optionalFieldOf("patch", Patch.NONE.item()).forGetter(Patch::item),
            AnnotationCodecs.SPOT.optionalFieldOf("patch_at", Patch.NONE.at()).forGetter(Patch::at),
            Codec.intRange(Patch.SMALLEST, Patch.LARGEST).optionalFieldOf("patch_size", Patch.NONE.size()).forGetter(Patch::size)
    ).apply(instance, Patch::new)).validate(patch -> patch.fits()
            ? DataResult.success(patch)
            : DataResult.error(() -> "the patch goes over the edge of the cover, which is " + Patch.COVER_WIDTH + " by " + Patch.COVER_HEIGHT));

    private static final Codec<Widget.Picture> PICTURE = RecordCodecBuilder.create(instance -> instance.group(
            ID.fieldOf("texture").forGetter(Widget.Picture::texture),
            Codec.intRange(1, Note.WIDEST - 2 * Note.SIDE).fieldOf("width").forGetter(Widget.Picture::width),
            ExtraCodecs.POSITIVE_INT.fieldOf("height").forGetter(Widget.Picture::height)
    ).apply(instance, Widget.Picture::new));

    private static final Map<String, MapCodec<? extends Widget>> WIDGETS = Map.of(
            "heading", LINE.fieldOf("text").xmap(Widget.Heading::new, Widget.Heading::text),
            "text", LINE.fieldOf("text").xmap(Widget.Text::new, Widget.Text::text),
            "image", RecordCodecBuilder.<Widget.Image>mapCodec(instance -> instance.group(
                    ID.fieldOf("texture").forGetter(Widget.Image::texture),
                    ID.optionalFieldOf("coloured").forGetter(Widget.Image::coloured),
                    Codec.STRING.optionalFieldOf("quest").forGetter(Widget.Image::quest),
                    Codec.BOOL.optionalFieldOf("taped", true).forGetter(Widget.Image::taped),
                    ExtraCodecs.POSITIVE_INT.fieldOf("width").forGetter(Widget.Image::width),
                    ExtraCodecs.POSITIVE_INT.fieldOf("height").forGetter(Widget.Image::height),
                    LINE.optionalFieldOf("caption").forGetter(Widget.Image::caption),
                    AnnotationCodecs.SPOT.optionalFieldOf("at").forGetter(Widget.Image::at)
            ).apply(instance, Widget.Image::new)),
            "item", sketch(Widget.Subject.ITEM, "item", ITEM_ID, MapCodec.unit(0)),
            "entity", sketch(Widget.Subject.ENTITY, "entity", ENTITY_ID, Codec.INT.optionalFieldOf("turn", THREE_QUARTER_VIEW)),
            "note", RecordCodecBuilder.<Widget.Note>mapCodec(instance -> instance.group(
                    Codec.STRING.fieldOf("id").forGetter(Widget.Note::id),
                    Codec.STRING.optionalFieldOf("colour", Note.COLOURS.getFirst()).forGetter(Widget.Note::colour),
                    LINE.optionalFieldOf("text").forGetter(Widget.Note::text),
                    PICTURE.optionalFieldOf("picture").forGetter(Widget.Note::picture),
                    Codec.intRange(Note.NARROWEST, Note.WIDEST).optionalFieldOf("width", Note.WIDTH).forGetter(Widget.Note::width),
                    AnnotationCodecs.SPOT.fieldOf("at").forGetter(Widget.Note::at)
            ).apply(instance, Widget.Note::new)),
            "quest", Codec.STRING.fieldOf("quest").xmap(Widget.QuestEntry::new, Widget.QuestEntry::quest));

    private static MapCodec<Widget.Sketch> sketch(Widget.Subject subject, String field, Codec<String> id, MapCodec<Integer> turn) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                id.fieldOf(field).forGetter(Widget.Sketch::id),
                turn.forGetter(Widget.Sketch::turn),
                Codec.STRING.optionalFieldOf("quest").forGetter(Widget.Sketch::quest),
                Codec.BOOL.optionalFieldOf("taped", true).forGetter(Widget.Sketch::taped),
                Codec.intRange(1, Spot.TEXT_WIDTH).fieldOf("width").forGetter(Widget.Sketch::width),
                Codec.intRange(1, Spot.PAGE_HEIGHT).fieldOf("height").forGetter(Widget.Sketch::height),
                LINE.optionalFieldOf("caption").forGetter(Widget.Sketch::caption),
                AnnotationCodecs.SPOT.optionalFieldOf("at").forGetter(Widget.Sketch::at)
        ).apply(instance, (name, turned, quest, taped, width, height, caption, at) -> new Widget.Sketch(subject, name, turned, quest, taped, width, height, caption, at)));
    }

    private static final Map<String, MapCodec<? extends TrackedObjective>> OBJECTIVES = Map.of(
            "marginalia:item", ItemObjective.CODEC,
            "marginalia:checkmark", CheckmarkObjective.CODEC,
            "marginalia:stat", StatObjective.CODEC,
            "marginalia:advancement", AdvancementObjective.CODEC,
            "marginalia:location", LocationObjective.CODEC,
            "marginalia:look_at", LookObjective.CODEC,
            "marginalia:experience", ExperienceObjective.CODEC,
            "marginalia:tag", TagObjective.CODEC,
            "marginalia:fluid", FluidObjective.CODEC,
            "marginalia:energy", EnergyObjective.CODEC);

    private static final Map<String, MapCodec<? extends GivenReward>> REWARDS = Map.of(
            "marginalia:item", ItemReward.CODEC,
            "marginalia:experience", ExperienceReward.CODEC,
            "marginalia:command", CommandReward.CODEC,
            "marginalia:loot_table", LootReward.CODEC);

    private static final MapCodec<ChoiceReward> CHOICE = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.nonEmptyMap(Codec.unboundedMap(Codec.STRING, BookCodecs.<GivenReward>byType("reward", REWARDS))).fieldOf("options").forGetter(ChoiceReward::options),
            LINE.optionalFieldOf("label").forGetter(ChoiceReward::label)
    ).apply(instance, ChoiceReward::new));

    private static final Map<String, MapCodec<? extends GivenReward>> REWARDS_AND_CHOICES = Stream.concat(REWARDS.entrySet().stream(), Stream.of(Map.entry("marginalia:choice", CHOICE)))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

    private static final Codec<Quest.Hidden> HIDDEN = Codec.STRING.comapFlatMap(when -> switch (when) {
        case "until_unlocked" -> DataResult.success(Quest.Hidden.UNTIL_UNLOCKED);
        case "until_complete" -> DataResult.success(Quest.Hidden.UNTIL_COMPLETE);
        default -> DataResult.error(() -> "hidden can be until_unlocked or until_complete, not " + when);
    }, hidden -> hidden.name().toLowerCase(Locale.ROOT));

    private static final MapCodec<Quest.Rules> RULES = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("requires_count", Quest.Rules.ALL).forGetter(Quest.Rules::requiresCount),
            Codec.BOOL.optionalFieldOf("optional", false).forGetter(Quest.Rules::optional),
            HIDDEN.optionalFieldOf("hidden", Quest.Hidden.NEVER).forGetter(Quest.Rules::hidden),
            Codec.BOOL.optionalFieldOf("early_progress", false).forGetter(Quest.Rules::earlyProgress),
            Codec.BOOL.optionalFieldOf("repeatable", false).forGetter(Quest.Rules::repeatable),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("cooldown", 0).forGetter(Quest.Rules::cooldown)
    ).apply(instance, Quest.Rules::new));

    private static final Codec<Quest> QUEST = RecordCodecBuilder.create(instance -> instance.group(
            LINE.fieldOf("title").forGetter(Quest::title),
            Codec.STRING.listOf().optionalFieldOf("requires", List.of()).forGetter(Quest::requires),
            RULES.forGetter(Quest::rules),
            Codec.unboundedMap(Codec.STRING, byType("objective", OBJECTIVES)).fieldOf("objectives").forGetter(quest -> cast(quest.objectives())),
            Codec.unboundedMap(Codec.STRING, byType("reward", REWARDS_AND_CHOICES)).optionalFieldOf("rewards", Map.of()).forGetter(quest -> cast(quest.rewards()))
    ).apply(instance, (title, requires, rules, objectives, rewards) -> new Quest(title, requires, rules, cast(objectives), cast(rewards))));

    private static final Codec<List<Widget>> PAGE = byType("widget", WIDGETS).listOf();

    private static final Codec<Spread> SPREAD = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(Spread::id),
            Codec.STRING.optionalFieldOf("quest").forGetter(Spread::quest),
            PAGE.optionalFieldOf("left", List.of()).forGetter(Spread::left),
            PAGE.optionalFieldOf("right", List.of()).forGetter(Spread::right)
    ).apply(instance, Spread::new));

    private static final Codec<Boolean> SHARED = Codec.STRING.comapFlatMap(who -> switch (who) {
        case "team" -> DataResult.success(true);
        case "player" -> DataResult.success(false);
        default -> DataResult.error(() -> "expected team or player, not " + who);
    }, shared -> shared ? "team" : "player");

    private static final Codec<Book> BOOK = RecordCodecBuilder.create(instance -> instance.group(
            LINE.fieldOf("title").forGetter(Book::title),
            ID.listOf().fieldOf("chapters").forGetter(Book::chapters),
            Codec.BOOL.optionalFieldOf("give_on_first_join", false).forGetter(Book::giveOnFirstJoin),
            Codec.BOOL.optionalFieldOf("keep_on_death", false).forGetter(Book::keepOnDeath),
            Codec.BOOL.optionalFieldOf("quick_open", false).forGetter(Book::quickOpen),
            SHARED.optionalFieldOf("progress", true).forGetter(Book::teamProgress),
            SHARED.optionalFieldOf("rewards", false).forGetter(Book::teamRewards),
            DYE.optionalFieldOf("cover_colour", "").forGetter(Book::coverColour),
            PATCH.forGetter(Book::patch)
    ).apply(instance, Book::new));

    private static final Codec<Chapter> CHAPTER = RecordCodecBuilder.create(instance -> instance.group(
            LINE.fieldOf("title").forGetter(Chapter::title),
            ITEM_ID.optionalFieldOf("icon", "minecraft:paper").forGetter(Chapter::icon),
            DYE.optionalFieldOf("tab_colour", "").forGetter(Chapter::tabColour),
            Codec.unboundedMap(Codec.STRING, QUEST).optionalFieldOf("quests", Map.of()).forGetter(Chapter::quests),
            SPREAD.listOf().fieldOf("spreads").forGetter(Chapter::spreads)
    ).apply(instance, Chapter::new));

    public static Book book(JsonObject json) {
        return BOOK.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    public static Quest quest(JsonObject json) {
        return QUEST.parse(JsonOps.INSTANCE, json).getOrThrow();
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
