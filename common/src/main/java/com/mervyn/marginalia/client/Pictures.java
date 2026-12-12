package com.mervyn.marginalia.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.glavo.webp.WebPFrame;
import org.glavo.webp.WebPImage;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

public class Pictures {

    public record Size(int width, int height) {

        public Size fitInto(int mostWidth, int mostHeight) {
            float scale = Math.min((float) mostWidth / width, (float) mostHeight / height);
            return new Size(Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)));
        }
    }

    public static boolean isPicture(String path) {
        return path.endsWith(".png") || path.endsWith(".webp");
    }

    public static List<String> all() {
        return Minecraft.getInstance().getResourceManager().listResources("textures", id -> isPicture(id.getPath())).keySet().stream()
                .map(Identifier::toString).toList();
    }

    public static Size size(Identifier id) throws IOException {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(id)) {
            if (id.getPath().endsWith(".webp")) {
                WebPFrame frame = WebPImage.read(stream).getFirstFrame();
                return new Size(frame.getWidth(), frame.getHeight());
            }
            try (NativeImage image = NativeImage.read(stream)) {
                return new Size(image.getWidth(), image.getHeight());
            }
        }
    }
}
