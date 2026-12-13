package com.mervyn.marginalia.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Spot;
import com.mervyn.marginalia.editor.PackFolder;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public class Pictures {

    public record Size(int width, int height) {

        public Size fitInto(int mostWidth, int mostHeight) {
            float scale = Math.min((float) mostWidth / width, (float) mostHeight / height);
            return new Size(Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)));
        }
    }

    private static final String OWN_PACK = "marginalia_pictures";
    private static final String FOLDER = "textures/journal/";
    private static final int SHARPEST_GUI_SCALE = 4;
    private static final int WIDEST = Spot.TEXT_WIDTH * SHARPEST_GUI_SCALE;
    private static final int TALLEST = Page.HEIGHT * SHARPEST_GUI_SCALE;

    public static boolean isPicture(String path) {
        return path.endsWith(".png") || path.endsWith(".webp");
    }

    public static List<String> all() {
        return Minecraft.getInstance().getResourceManager().listResources("textures", id -> isPicture(id.getPath())).keySet().stream()
                .map(Identifier::toString).toList();
    }

    public static Size size(String texture, int mostWidth, int mostHeight) {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(Identifier.parse(texture));
             NativeImage image = decode(stream.readAllBytes())) {
            return new Size(image.getWidth(), image.getHeight()).fitInto(mostWidth, mostHeight);
        } catch (IOException | RuntimeException e) {
            Constants.LOG.error("Could not measure {}", texture, e);
            return new Size(mostWidth, mostHeight);
        }
    }

    public static void put(JsonObject widget, String texture) {
        boolean hasHeight = widget.get("height") instanceof JsonPrimitive height && height.isNumber();
        Size size = size(texture, Spot.TEXT_WIDTH, hasHeight ? widget.get("height").getAsInt() : Page.HEIGHT);
        widget.addProperty("texture", texture);
        widget.addProperty("width", size.width());
        widget.addProperty("height", size.height());
    }

    private static String type(byte[] file) {
        String start = new String(file, 0, Math.min(file.length, 12), StandardCharsets.ISO_8859_1);
        return start.startsWith("RIFF") && start.endsWith("WEBP") ? ".webp" : start.startsWith("\u0089PNG") ? ".png" : "";
    }

    private static NativeImage decode(byte[] file) throws IOException {
        if (type(file).equals(".webp")) {
            return WebpTexture.decode(new ByteArrayInputStream(file));
        }
        ByteBuffer bytes = MemoryUtil.memAlloc(file.length).put(file).flip();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer width = stack.mallocInt(1);
            IntBuffer height = stack.mallocInt(1);
            ByteBuffer pixels = STBImage.stbi_load_from_memory(bytes, width, height, stack.mallocInt(1), NativeImage.Format.RGBA.components());
            if (pixels == null) {
                throw new IOException(STBImage.stbi_failure_reason());
            }
            NativeImage image = new NativeImage(width.get(0), height.get(0), false);
            MemoryUtil.memCopy(MemoryUtil.memAddress(pixels), image.getPointer(), pixels.remaining());
            STBImage.stbi_image_free(pixels);
            return image;
        } finally {
            MemoryUtil.memFree(bytes);
        }
    }

    private static Path packFor(String namespace) {
        Minecraft minecraft = Minecraft.getInstance();
        Path packs = minecraft.getResourcePackDirectory();
        return minecraft.getResourcePackRepository().getSelectedIds().stream().filter(id -> id.startsWith(PackFolder.ID_PREFIX))
                .map(id -> packs.resolve(id.substring(PackFolder.ID_PREFIX.length())))
                .filter(pack -> Files.isDirectory(pack.resolve("assets").resolve(namespace)))
                .reduce((lower, higher) -> higher).orElse(packs.resolve(OWN_PACK));
    }

    public static String packName(String namespace) {
        return packFor(namespace).getFileName().toString();
    }

    public static Identifier keep(Path file, String namespace) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        Path pack = packFor(namespace);
        Path folder = pack.resolve("assets").resolve(namespace).resolve(FOLDER);
        Path fresh = folder.resolve("picture.new");
        String type = type(bytes);
        try (NativeImage image = decode(bytes)) {
            PackFolder.describe(pack, PackType.CLIENT_RESOURCES, Component.translatable("marginalia.edit.picture_pack"));
            Files.createDirectories(folder);
            if (image.getWidth() > WIDEST || image.getHeight() > TALLEST) {
                Size size = new Size(image.getWidth(), image.getHeight()).fitInto(WIDEST, TALLEST);
                try (NativeImage smaller = new NativeImage(size.width(), size.height(), false)) {
                    image.resizeSubRectTo(0, 0, image.getWidth(), image.getHeight(), smaller);
                    smaller.writeToFile(fresh);
                }
                type = ".png";
            } else if (type.isEmpty()) {
                image.writeToFile(fresh);
                type = ".png";
            } else {
                Files.write(fresh, bytes);
            }
        }
        Identifier id = Identifier.fromNamespaceAndPath(namespace, FOLDER + settle(fresh, cleanName(file), type));
        Minecraft.getInstance().getTextureManager().release(id);
        WebpTexture.forget(id);
        return id;
    }

    private static String cleanName(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT).replaceFirst("\\.[^.]*$", "").replaceAll("[^a-z0-9_-]+", "_").replaceAll("^_+|_+$", "");
        return name.isEmpty() ? "picture" : name;
    }

    private static String settle(Path fresh, String name, String type) throws IOException {
        for (int number = 1; ; number++) {
            Path target = fresh.resolveSibling((number == 1 ? name : name + "_" + number) + type);
            if (!Files.exists(target)) {
                Files.move(fresh, target);
            } else if (Files.mismatch(fresh, target) >= 0) {
                continue;
            }
            Files.deleteIfExists(fresh);
            return target.getFileName().toString();
        }
    }

    public static CompletableFuture<Void> load(List<Identifier> pictures) {
        Minecraft minecraft = Minecraft.getInstance();
        if (pictures.stream().allMatch(id -> minecraft.getResourceManager().getResource(id).isPresent())) {
            return CompletableFuture.completedFuture(null);
        }
        PackRepository packs = minecraft.getResourcePackRepository();
        String pack = PackFolder.ID_PREFIX + packName(pictures.getFirst().getNamespace());
        packs.reload();
        if (packs.addPack(pack)) {
            minecraft.options.resourcePacks.add(pack);
            minecraft.options.save();
        }
        return minecraft.reloadResourcePacks();
    }
}
