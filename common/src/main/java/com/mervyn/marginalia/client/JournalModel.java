package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Note;
import com.mervyn.marginalia.core.Opening;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.item.JournalItem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class JournalModel implements ItemModel {

    public static final Identifier ID = Constants.id("journal");

    private static final int COVER_IN_PAGE_TURNS = 2;
    private static final float MIDDLE = 8 / 16F;
    private static final Map<LivingEntity, Map<HumanoidArm, Opening>> HELD = new WeakHashMap<>();

    private record Cover(ItemPart front, ItemPart back, ItemPart spine) {

        static Cover bake(CoverLook look, BakingContext context) {
            return new Cover(ItemPart.bake(look.front, context), ItemPart.bake(look.back, context), ItemPart.bake(look.spine, context));
        }
    }

    private record Stage(int from, float half, Cover cover, Cover coverToDye, ItemPart strap, ItemPart looseStrap) {
    }

    private final Unbaked look;
    private final List<Stage> stages;
    private final ItemPart ribbon;
    private final ItemPart note;
    private final SewnPatch patch;
    private final Matrix4fc placed;
    private final float hinge;
    private final float centre;
    private final float widest;

    private JournalModel(Unbaked look, BakingContext context, Matrix4fc placed) {
        this.look = look;
        this.placed = placed;
        hinge = look.hinge / 16;
        centre = look.centre / 16;
        widest = (float) Math.toRadians(look.opensTo);
        stages = look.stages.stream().map(stage -> new Stage(stage.from, stage.pages / 32F,
                Cover.bake(stage.cover, context), Cover.bake(stage.coverToDye, context),
                ItemPart.bake(stage.strap, context), ItemPart.bake(stage.looseStrap, context))).toList();
        ribbon = ItemPart.bake(look.ribbon, context);
        note = ItemPart.bake(look.note, context);
        patch = new SewnPatch(look.patch, context);
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
                       @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        int wear = JournalItem.wear(item);
        Stage stage = stages.stream().filter(candidate -> candidate.from <= wear).reduce(stages.getFirst(), (first, second) -> second);
        Annotations annotations = JournalItem.annotations(item);
        float open = openness(displayContext, owner);
        output.appendModelIdentityElement(this);
        output.appendModelIdentityElement(stage);
        output.appendModelIdentityElement(annotations);
        output.appendModelIdentityElement(open);

        Matrix4f whole = new Matrix4f(placed);
        if (isThirdPerson(displayContext)) {
            whole.translate(centre, 0, MIDDLE).rotateY(open * (float) Math.PI).translate(-centre, 0, -MIDDLE);
        }
        Matrix4f back = turned(whole.translate(open * (centre - hinge), 0, 0), -open * ((float) Math.PI - widest) / 2, 0);
        Matrix4f front = turned(new Matrix4f(back), -open * widest, 0);
        Matrix4f spine = turned(new Matrix4f(back), -open * widest / 2, open * (stage.half + 1 / 16F));
        Book book = ClientLibrary.book(item);
        boolean dyed = book != null && !book.coverColour().isEmpty();
        Cover cover = dyed ? stage.coverToDye : stage.cover;
        ModelRenderProperties properties = cover.back.properties();
        List<ItemStackRenderState.LayerRenderState> leather = List.of(
                cover.back.add(output, back, properties, displayContext),
                cover.front.add(output, front, properties, displayContext),
                cover.spine.add(output, spine, properties, displayContext));
        if (dyed) {
            int dye = Ink.ink().dyed(book.coverColour());
            output.appendModelIdentityElement(dye);
            leather.forEach(layer -> layer.tintLayers().add(dye));
        }
        (open == 0 ? stage.strap : stage.looseStrap).add(output, back, properties, displayContext);
        if (book != null) {
            patch.add(output, item, book, new Matrix4f(front).translate(0, 0, stage.half + 1 / 16F), properties, resolver, displayContext, level, owner, seed);
        }

        look.ribbonPlaces.forEach((colour, x) -> {
            if (annotations.ribbons().containsKey(colour)) {
                ribbon.add(output, new Matrix4f(back).translate(x / 16, 0, 0), properties, displayContext).tintLayers().add(Ink.ink().dyed(colour));
            }
        });
        List<Note> notes = annotations.notes();
        for (int i = 0; i < notes.size(); i++) {
            Note stuck = notes.get(i);
            float down = (float) stuck.spot().y() / (Spot.PAGE_HEIGHT - Note.HEIGHT);
            float y = look.noteHighest + (look.noteLowest - look.noteHighest) * Math.clamp(down, 0, 1);
            float deep = stage.half * (i + 1) / (notes.size() + 1);
            note.add(output, new Matrix4f(stuck.right() ? back : front).translate(0, y / 16, stuck.right() ? MIDDLE - deep : MIDDLE + deep), properties, displayContext)
                    .tintLayers().add(Ink.ink().dyed(stuck.colour()));
        }
    }

    private Matrix4f turned(Matrix4f matrix, float angle, float outwards) {
        return matrix.translate(hinge, 0, MIDDLE).rotateY(angle).translate(-hinge - outwards, 0, -MIDDLE);
    }

    private static boolean isThirdPerson(ItemDisplayContext displayContext) {
        return displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || displayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    private static float openness(ItemDisplayContext displayContext, @Nullable ItemOwner owner) {
        int millis = COVER_IN_PAGE_TURNS * ClientConfig.turnMillis();
        LivingEntity holder = owner == null ? null : owner.asLivingEntity();
        if (holder == null || !displayContext.firstPerson() && !isThirdPerson(displayContext)) {
            return 0;
        }
        HumanoidArm arm = displayContext.leftHand() ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
        boolean reading = holder.isUsingItem() && arm == (holder.getUsedItemHand() == InteractionHand.MAIN_HAND ? holder.getMainArm() : holder.getMainArm().getOpposite());
        return HELD.computeIfAbsent(holder, someone -> new HashMap<>()).computeIfAbsent(arm, side -> new Opening()).move(reading, Util.getMillis(), millis);
    }

    public record CoverLook(Identifier front, Identifier back, Identifier spine) {

        private static final Codec<CoverLook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("front").forGetter(CoverLook::front),
                Identifier.CODEC.fieldOf("back").forGetter(CoverLook::back),
                Identifier.CODEC.fieldOf("spine").forGetter(CoverLook::spine)
        ).apply(instance, CoverLook::new));
    }

    public record StageLook(int from, int pages, CoverLook cover, CoverLook coverToDye, Identifier strap, Identifier looseStrap) {

        private static final Codec<StageLook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, 100).fieldOf("from").forGetter(StageLook::from),
                ExtraCodecs.POSITIVE_INT.fieldOf("pages").forGetter(StageLook::pages),
                CoverLook.CODEC.fieldOf("cover").forGetter(StageLook::cover),
                CoverLook.CODEC.fieldOf("cover_to_dye").forGetter(StageLook::coverToDye),
                Identifier.CODEC.fieldOf("strap").forGetter(StageLook::strap),
                Identifier.CODEC.fieldOf("loose_strap").forGetter(StageLook::looseStrap)
        ).apply(instance, StageLook::new));
    }

    public record Unbaked(List<StageLook> stages, float hinge, float centre, float opensTo, Identifier ribbon, Map<String, Float> ribbonPlaces, Identifier note, float noteHighest, float noteLowest, SewnPatch.Look patch) implements ItemModel.Unbaked {

        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.nonEmptyList(StageLook.CODEC.listOf()).fieldOf("stages").forGetter(Unbaked::stages),
                Codec.FLOAT.fieldOf("hinge").forGetter(Unbaked::hinge),
                Codec.FLOAT.fieldOf("centre").forGetter(Unbaked::centre),
                Codec.floatRange(0, 180).fieldOf("opens_to").forGetter(Unbaked::opensTo),
                Identifier.CODEC.fieldOf("ribbon").forGetter(Unbaked::ribbon),
                Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("ribbon_places").forGetter(Unbaked::ribbonPlaces),
                Identifier.CODEC.fieldOf("note").forGetter(Unbaked::note),
                Codec.FLOAT.fieldOf("note_highest").forGetter(Unbaked::noteHighest),
                Codec.FLOAT.fieldOf("note_lowest").forGetter(Unbaked::noteLowest),
                SewnPatch.Look.CODEC.fieldOf("patch").forGetter(Unbaked::patch)
        ).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            stages.forEach(stage -> List.of(stage.cover.front, stage.cover.back, stage.cover.spine, stage.coverToDye.front, stage.coverToDye.back, stage.coverToDye.spine,
                    stage.strap, stage.looseStrap).forEach(resolver::markDependency));
            resolver.markDependency(ribbon);
            resolver.markDependency(note);
            resolver.markDependency(patch.model());
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transformation) {
            return new JournalModel(this, context, transformation);
        }
    }
}
