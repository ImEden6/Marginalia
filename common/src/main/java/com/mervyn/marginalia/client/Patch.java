package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Book;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

class Patch {

    private static final float FLATTENED = 0.05F;

    record Look(Identifier model, Vector3fc centre, float itemSize) {

        static final Codec<Look> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("model").forGetter(Look::model),
                ExtraCodecs.VECTOR3F.fieldOf("centre").forGetter(Look::centre),
                ExtraCodecs.POSITIVE_FLOAT.fieldOf("item_size").forGetter(Look::itemSize)
        ).apply(instance, Look::new));
    }

    private static final SpecialModelRenderer<ItemStackRenderState> INSIDE = new SpecialModelRenderer<>() {
        @Override
        public void submit(@Nullable ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
            item.submit(pose, collector, light, overlay, outline);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
        }

        @Override
        public @Nullable ItemStackRenderState extractArgument(ItemStack stack) {
            return null;
        }
    };

    private final ItemPart scrap;
    private final Vector3f centre;
    private final float size;

    Patch(Look look, ItemModel.BakingContext context) {
        scrap = ItemPart.bake(look.model, context);
        centre = new Vector3f(look.centre).div(16);
        size = look.itemSize / 16;
    }

    static ItemStack item(Book book) {
        return book.patch().isEmpty() ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(book.patch())));
    }

    void add(ItemStackRenderState output, ItemStack journal, Book book, Matrix4fc on, ModelRenderProperties properties, ItemModelResolver resolver,
             ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        ItemStack item = item(book);
        if (item.isEmpty() || item.is(journal.getItem())) {
            return;
        }
        scrap.add(output, on, properties, displayContext);
        TrackingItemStackRenderState inside = new TrackingItemStackRenderState();
        resolver.updateForTopItem(inside, item, ItemDisplayContext.GUI, level, owner, seed);
        output.appendModelIdentityElement(inside.getModelIdentity());
        if (inside.isAnimated()) {
            output.setAnimated();
        }
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        properties.applyToLayer(layer, displayContext);
        layer.setLocalTransform(new Matrix4f(on).translate(centre).scale(size, size, size * FLATTENED));
        layer.setupSpecialModel(INSIDE, inside);
    }
}
