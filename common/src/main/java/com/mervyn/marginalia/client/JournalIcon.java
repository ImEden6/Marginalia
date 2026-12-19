package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

public class JournalIcon implements ItemModel {

    public static final Identifier ID = Constants.id("journal_icon");

    private final ItemPart icon;
    private final ItemPart iconToDye;
    private final SewnPatch patch;
    private final Matrix4fc placed;

    private JournalIcon(Unbaked look, BakingContext context, Matrix4fc placed) {
        icon = ItemPart.bake(look.icon, context);
        iconToDye = ItemPart.bake(look.iconToDye, context);
        patch = new SewnPatch(look.patch, context);
        this.placed = placed;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
                       @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        output.appendModelIdentityElement(this);
        icon.add(output, placed, icon.properties(), displayContext);
        Book book = ClientLibrary.book(item);
        if (book == null) {
            return;
        }
        if (!book.coverColour().isEmpty()) {
            int dye = Ink.ink().dyed(book.coverColour());
            output.appendModelIdentityElement(dye);
            iconToDye.add(output, placed, icon.properties(), displayContext).tintLayers().add(dye);
        }
        patch.add(output, item, book, placed, icon.properties(), resolver, displayContext, level, owner, seed);
    }

    public record Unbaked(Identifier icon, Identifier iconToDye, SewnPatch.Look patch) implements ItemModel.Unbaked {

        public static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("icon").forGetter(Unbaked::icon),
                Identifier.CODEC.fieldOf("icon_to_dye").forGetter(Unbaked::iconToDye),
                SewnPatch.Look.CODEC.fieldOf("patch").forGetter(Unbaked::patch)
        ).apply(instance, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            resolver.markDependency(icon);
            resolver.markDependency(iconToDye);
            resolver.markDependency(patch.model());
        }

        @Override
        public ItemModel bake(BakingContext context, Matrix4fc transformation) {
            return new JournalIcon(this, context, transformation);
        }
    }
}
