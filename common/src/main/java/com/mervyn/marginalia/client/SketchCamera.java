package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Pencil;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.ProjectionType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

import java.util.function.Consumer;

public class SketchCamera {

    private static final int SIZE = 512;
    private static final float SUBJECT = SIZE / 2F;
    private static final float FAR = 1000;
    private static final float TILT = (float) Math.toRadians(-12);

    private interface Subject {

        void submit(PoseStack pose, SubmitNodeCollector collector);
    }

    public static void item(ItemStack stack, float zoom, Consumer<Pencil.Picture> then) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStackRenderState state = new ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, minecraft.level, null, 0);
        capture(state.usesBlockLight() ? Lighting.Entry.ITEMS_3D : Lighting.Entry.ITEMS_FLAT, SUBJECT * zoom, (pose, collector) -> {
            pose.scale(1, -1, -1);
            state.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        }, then);
    }

    public static void entity(EntityType<?> type, int turn, float zoom, Consumer<Pencil.Picture> then) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = type.create(minecraft.level, EntitySpawnReason.LOAD);
        if (entity == null) {
            throw new IllegalStateException("it is switched off in this world");
        }
        entity.setYRot(0);
        entity.setYBodyRot(0);
        entity.setYHeadRot(0);
        entity.setOldPosAndRot();
        EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
        EntityRenderState state = dispatcher.getRenderer(entity).createRenderState(entity, 1);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        capture(Lighting.Entry.ENTITY_IN_UI, SUBJECT * zoom / Math.max(entity.getBbHeight(), entity.getBbWidth()), (pose, collector) -> {
            pose.translate(0, entity.getBbHeight() / 2, 0);
            pose.mulPose(new Quaternionf().rotationZ((float) Math.PI).rotateX(TILT).rotateY((float) Math.toRadians(180 - turn)));
            dispatcher.submit(state, new CameraRenderState(), 0, 0, 0, pose, collector);
        }, then);
    }

    private static void capture(Lighting.Entry lighting, float scale, Subject subject, Consumer<Pencil.Picture> then) {
        Minecraft minecraft = Minecraft.getInstance();
        TextureTarget target = new TextureTarget("Marginalia sketch", SIZE, SIZE, true);
        FeatureRenderDispatcher features = minecraft.gameRenderer.getFeatureRenderDispatcher();
        Projection projection = new Projection();
        projection.setupOrtho(-FAR, FAR, SIZE, SIZE, true);
        try (ProjectionMatrixBuffer matrix = new ProjectionMatrixBuffer("Marginalia sketch")) {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorTexture(), 0, target.getDepthTexture(), 1);
            RenderSystem.outputColorTextureOverride = target.getColorTextureView();
            RenderSystem.outputDepthTextureOverride = target.getDepthTextureView();
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(matrix.getBuffer(projection), ProjectionType.ORTHOGRAPHIC);
            minecraft.gameRenderer.getLighting().setupFor(lighting);
            PoseStack pose = new PoseStack();
            pose.translate(SIZE / 2F, SIZE / 2F, 0);
            pose.scale(scale, scale, -scale);
            subject.submit(pose, features.getSubmitNodeStorage());
            features.renderAllFeatures();
            minecraft.renderBuffers().bufferSource().endBatch();
            read(target, then);
        } catch (RuntimeException e) {
            features.clearSubmitNodes();
            minecraft.renderBuffers().bufferSource().endBatch();
            target.destroyBuffers();
            throw e;
        } finally {
            RenderSystem.outputColorTextureOverride = null;
            RenderSystem.outputDepthTextureOverride = null;
            RenderSystem.restoreProjectionMatrix();
        }
    }

    private static void read(TextureTarget target, Consumer<Pencil.Picture> then) {
        GpuTexture texture = target.getColorTexture();
        int pixelSize = texture.getFormat().pixelSize();
        GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "Marginalia sketch", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) SIZE * SIZE * pixelSize);
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToBuffer(texture, buffer, 0, () -> {
            int[] pixels = new int[SIZE * SIZE];
            try (GpuBuffer.MappedView view = encoder.mapBuffer(buffer, true, false)) {
                for (int i = 0; i < pixels.length; i++) {
                    int abgr = view.data().getInt(i * pixelSize);
                    pixels[(SIZE - 1 - i / SIZE) * SIZE + i % SIZE] = abgr & 0xFF00FF00 | (abgr & 0xFF) << 16 | abgr >> 16 & 0xFF;
                }
            }
            buffer.close();
            target.destroyBuffers();
            then.accept(new Pencil.Picture(pixels, SIZE, SIZE));
        }, 0);
    }
}
