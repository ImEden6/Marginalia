package com.mervyn.marginalia.item;

import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.data.AnnotationCodecs;
import com.mervyn.marginalia.platform.Services;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

import java.util.function.Supplier;

public class ModItems {

    public static final Supplier<DataComponentType<Identifier>> BOOK_ID = Services.REGISTRY.component("book_id",
            builder -> builder.persistent(Identifier.CODEC).networkSynchronized(Identifier.STREAM_CODEC));

    public static final Supplier<DataComponentType<Annotations>> ANNOTATIONS = Services.REGISTRY.component("annotations",
            builder -> builder.ignoreSwapAnimation().persistent(AnnotationCodecs.ANNOTATIONS).networkSynchronized(ByteBufCodecs.fromCodec(AnnotationCodecs.ANNOTATIONS)));

    public static final Supplier<DataComponentType<Integer>> WEAR = Services.REGISTRY.component("wear",
            builder -> builder.ignoreSwapAnimation().persistent(ExtraCodecs.intRange(0, 100)).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final Supplier<JournalItem> JOURNAL = Services.REGISTRY.item("journal", properties -> new JournalItem(properties.stacksTo(1)));

    public static void init() {
    }
}
