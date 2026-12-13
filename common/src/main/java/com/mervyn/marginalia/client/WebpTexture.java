package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ReloadableTexture;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Util;
import org.glavo.webp.WebPFrame;
import org.glavo.webp.WebPImage;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class WebpTexture extends ReloadableTexture {

    private static final Map<Identifier, WebpTexture> TEXTURES = new HashMap<>();

    private boolean ready;

    public WebpTexture(Identifier id) {
        super(id);
    }

    public static boolean isReady(Identifier id) {
        return !id.getPath().endsWith(".webp") || TEXTURES.computeIfAbsent(id, WebpTexture::start).ready;
    }

    static void forget(Identifier id) {
        TEXTURES.remove(id);
    }

    private static WebpTexture start(Identifier id) {
        Minecraft minecraft = Minecraft.getInstance();
        WebpTexture texture = new WebpTexture(id);
        CompletableFuture.supplyAsync(() -> texture.loadOrMissing(minecraft.getResourceManager()), Util.backgroundExecutor())
                .thenAcceptAsync(contents -> {
                    texture.apply(contents);
                    minecraft.getTextureManager().register(id, texture);
                    texture.ready = true;
                }, minecraft);
        return texture;
    }

    private TextureContents loadOrMissing(ResourceManager resources) {
        try {
            return loadContents(resources);
        } catch (Exception e) {
            Constants.LOG.error("Could not load picture {}", resourceId(), e);
            return TextureContents.createMissing();
        }
    }

    static NativeImage decode(InputStream stream) throws IOException {
        WebPFrame frame = WebPImage.read(stream).getFirstFrame();
        NativeImage image = new NativeImage(frame.getWidth(), frame.getHeight(), false);
        int[] pixels = frame.getArgbArray();
        for (int y = 0; y < frame.getHeight(); y++) {
            for (int x = 0; x < frame.getWidth(); x++) {
                image.setPixel(x, y, pixels[y * frame.getScanlineStride() + x]);
            }
        }
        return image;
    }

    @Override
    public TextureContents loadContents(ResourceManager resources) throws IOException {
        Resource resource = resources.getResourceOrThrow(resourceId());
        try (InputStream stream = resource.open()) {
            return new TextureContents(decode(stream), resource.metadata().getSection(TextureMetadataSection.TYPE).orElse(null));
        }
    }
}
