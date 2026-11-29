package com.mervyn.marginalia.data;

import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Edit;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.PageRef;
import com.mervyn.marginalia.core.Spot;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Map;

public class AnnotationCodecs {

    private static final Codec<PageRef> PAGE = Codec.string(0, 512).xmap(AnnotationCodecs::page, page -> page.chapter() + "#" + page.spread());

    static final Codec<Spot> SPOT = Codec.INT.listOf(2, 2).xmap(both -> new Spot(both.get(0), both.get(1)), spot -> List.of(spot.x(), spot.y()));

    private static final Codec<Note> NOTE = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(Note::id),
            Codec.STRING.fieldOf("writer").forGetter(Note::writer),
            Codec.STRING.fieldOf("name").forGetter(Note::name),
            Codec.STRING.fieldOf("colour").forGetter(Note::colour),
            Codec.STRING.fieldOf("text").forGetter(Note::text),
            PAGE.fieldOf("page").forGetter(Note::page),
            Codec.BOOL.fieldOf("right").forGetter(Note::right),
            SPOT.fieldOf("at").forGetter(Note::spot)
    ).apply(instance, Note::new));

    public static final Codec<Annotations> ANNOTATIONS = RecordCodecBuilder.create(instance -> instance.group(
            NOTE.listOf().optionalFieldOf("notes", List.of()).forGetter(Annotations::notes),
            Codec.unboundedMap(Codec.STRING, PAGE).optionalFieldOf("ribbons", Map.of()).forGetter(Annotations::ribbons),
            Codec.unboundedMap(Codec.STRING, SPOT).optionalFieldOf("moved", Map.of()).forGetter(Annotations::moved)
    ).apply(instance, Annotations::new));

    private static final Map<String, MapCodec<? extends Edit>> EDITS = Map.of(
            "stick", RecordCodecBuilder.<Edit.Stick>mapCodec(instance -> instance.group(
                    Codec.INT.fieldOf("id").forGetter(Edit.Stick::id),
                    Codec.STRING.fieldOf("colour").forGetter(Edit.Stick::colour),
                    PAGE.fieldOf("page").forGetter(Edit.Stick::page),
                    Codec.BOOL.fieldOf("right").forGetter(Edit.Stick::right),
                    SPOT.fieldOf("at").forGetter(Edit.Stick::spot)
            ).apply(instance, Edit.Stick::new)),
            "write", RecordCodecBuilder.<Edit.Write>mapCodec(instance -> instance.group(
                    Codec.INT.fieldOf("id").forGetter(Edit.Write::id),
                    Codec.STRING.fieldOf("colour").forGetter(Edit.Write::colour),
                    Codec.string(0, Note.LONGEST).fieldOf("text").forGetter(Edit.Write::text)
            ).apply(instance, Edit.Write::new)),
            "move", RecordCodecBuilder.<Edit.Move>mapCodec(instance -> instance.group(
                    Codec.INT.fieldOf("id").forGetter(Edit.Move::id),
                    PAGE.fieldOf("page").forGetter(Edit.Move::page),
                    Codec.BOOL.fieldOf("right").forGetter(Edit.Move::right),
                    SPOT.fieldOf("at").forGetter(Edit.Move::spot)
            ).apply(instance, Edit.Move::new)),
            "peel", Codec.INT.fieldOf("id").xmap(Edit.Peel::new, Edit.Peel::id),
            "slide", RecordCodecBuilder.<Edit.Slide>mapCodec(instance -> instance.group(
                    Codec.STRING.fieldOf("note").forGetter(Edit.Slide::printed),
                    SPOT.fieldOf("at").forGetter(Edit.Slide::spot)
            ).apply(instance, Edit.Slide::new)),
            "mark", RecordCodecBuilder.<Edit.Mark>mapCodec(instance -> instance.group(
                    Codec.STRING.fieldOf("ribbon").forGetter(Edit.Mark::ribbon),
                    PAGE.fieldOf("page").forGetter(Edit.Mark::page)
            ).apply(instance, Edit.Mark::new)),
            "unmark", Codec.STRING.fieldOf("ribbon").xmap(Edit.Unmark::new, Edit.Unmark::ribbon));

    public static final Codec<Edit> EDIT = Codec.STRING.partialDispatch("type", edit -> DataResult.success(type(edit)), type -> EDITS.containsKey(type)
            ? DataResult.success(EDITS.get(type))
            : DataResult.error(() -> "unknown edit " + type));

    private static String type(Edit edit) {
        return switch (edit) {
            case Edit.Stick stick -> "stick";
            case Edit.Write write -> "write";
            case Edit.Move move -> "move";
            case Edit.Peel peel -> "peel";
            case Edit.Slide slide -> "slide";
            case Edit.Mark mark -> "mark";
            case Edit.Unmark unmark -> "unmark";
        };
    }

    private static PageRef page(String text) {
        int hash = text.indexOf('#');
        return hash < 0 ? new PageRef(text, "") : new PageRef(text.substring(0, hash), text.substring(hash + 1));
    }
}
