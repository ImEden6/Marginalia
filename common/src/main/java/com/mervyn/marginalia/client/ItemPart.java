package com.mervyn.marginalia.client;

import com.google.common.base.Suppliers;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;

import java.util.function.Supplier;

record ItemPart(QuadCollection quads, Supplier<Vector3fc[]> extents, ModelRenderProperties properties) {

    static ItemPart bake(Identifier id, ItemModel.BakingContext context) {
        ResolvedModel model = context.blockModelBaker().getModel(id);
        TextureSlots textures = model.getTopTextureSlots();
        QuadCollection quads = model.bakeTopGeometry(textures, context.blockModelBaker(), BlockModelRotation.IDENTITY);
        return new ItemPart(quads, Suppliers.memoize(() -> CuboidItemModelWrapper.computeExtents(quads.getAll())),
                ModelRenderProperties.fromResolvedModel(context.blockModelBaker(), model, textures));
    }

    ItemStackRenderState.LayerRenderState add(ItemStackRenderState output, Matrix4fc transform, ModelRenderProperties properties, ItemDisplayContext displayContext) {
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        layer.setExtents(extents);
        layer.setLocalTransform(transform);
        properties.applyToLayer(layer, displayContext);
        layer.prepareQuadList().addAll(quads.getAll());
        return layer;
    }
}
