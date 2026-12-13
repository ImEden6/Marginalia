package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.BookScreen;
import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.client.EditScreen;
import com.mervyn.marginalia.client.Page;
import com.mervyn.marginalia.core.Spread;
import com.mervyn.marginalia.core.Widget;
import com.mervyn.marginalia.network.AskToEditPayload;
import com.mervyn.marginalia.platform.Services;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;
import static com.mervyn.marginalia.gametest.BookScreenTest.hover;

public class PicturesTest implements FabricClientGameTest {

    private static final String CHAPTER = "fieldnotes:journal/first_steps";
    private static final Identifier PHOTO = Identifier.parse("fieldnotes:textures/journal/my_photo_1.png");
    private static final Identifier SKETCH = Identifier.parse("fieldnotes:textures/journal/hut.webp");

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
        context.getInput().resizeWindow(1280, 720);
        try (TestSingleplayerContext game = context.worldBuilder().adjustSettings(world -> world.setAllowCommands(true)).create()) {
            Path folder = Files.createTempDirectory("pictures");
            Path photo = photo(folder.resolve("My Photo (1).JPG"));
            Path sketch = folder.resolve("hut.webp");
            try (InputStream stream = PicturesTest.class.getResourceAsStream("/assets/fieldnotes/textures/journal/hut_sketch.webp")) {
                Files.copy(stream, sketch);
            }
            Path text = Files.writeString(folder.resolve("notes.txt"), "not a picture");

            game.getServer().runCommand("gamemode creative @a");
            game.getServer().runCommand("give @a marginalia:journal[marginalia:book_id=\"fieldnotes:journal\"]");
            context.waitFor(minecraft -> !minecraft.player.getMainHandItem().isEmpty() && minecraft.player.canUseGameMasterBlocks());
            context.getInput().pressKey(options -> options.keyUse);
            context.waitForScreen(BookScreen.class);
            context.waitTicks(5);
            context.getInput().pressKey(InputConstants.KEY_HOME);
            context.waitTicks(20);
            context.getInput().pressKey(InputConstants.KEY_RIGHT);
            context.waitTicks(20);
            context.runOnClient(minecraft -> Services.NETWORK.toServer(new AskToEditPayload()));
            context.waitForScreen(EditScreen.class);
            int before = context.computeOnClient(minecraft -> firstSpread().left().size() + firstSpread().right().size());

            hover(context, 72, 60);
            drop(context, List.of(photo));
            context.waitFor(minecraft -> minecraft.getOverlay() == null && minecraft.getResourceManager().getResource(PHOTO).isPresent());
            context.waitTicks(10);
            context.takeScreenshot("drop_photo");
            check("the pack stays on", context.computeOnClient(minecraft -> minecraft.options.resourcePacks.contains("file/marginalia_pictures")));
            Path kept = context.computeOnClient(minecraft -> minecraft.getResourcePackDirectory()).resolve("marginalia_pictures/assets/fieldnotes/textures/journal");
            BufferedImage shrunk = ImageIO.read(kept.resolve("my_photo_1.png").toFile());
            check("the photo was shrunk", shrunk.getWidth() == 464 && shrunk.getHeight() == 261);

            hover(context, Page.WIDTH + 60, 150);
            drop(context, List.of(sketch, text));
            check("no reload this time", context.computeOnClient(minecraft -> minecraft.getOverlay() == null && minecraft.getResourceManager().getResource(SKETCH).isPresent()));
            context.waitTicks(20);
            context.takeScreenshot("drop_webp_and_text");
            check("a small WebP is kept as it is", Files.mismatch(sketch, kept.resolve("hut.webp")) == -1);

            drop(context, List.of(photo));
            context.waitTicks(10);
            context.takeScreenshot("drop_onto_picture");
            try (Stream<Path> files = Files.list(kept)) {
                check("the same picture isn't kept twice", files.count() == 2);
            }

            context.runOnClient(minecraft -> minecraft.screen.keyPressed(new KeyEvent(InputConstants.KEY_S, 0, InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER)));
            context.waitFor(minecraft -> firstSpread().left().size() + firstSpread().right().size() == before + 2);
            context.waitTicks(5);
            Widget.Image onTheRight = (Widget.Image) context.computeOnClient(minecraft -> firstSpread().right().getLast());
            check("the second drop replaced the hut", onTheRight.texture().equals(PHOTO.toString()) && onTheRight.width() == 87 && onTheRight.height() == 49);
            context.setScreen(() -> null);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static Spread firstSpread() {
        return ClientLibrary.library().chapters().get(CHAPTER).spreads().getFirst();
    }

    private static void drop(ClientGameTestContext context, List<Path> files) {
        context.waitTicks(1);
        context.runOnClient(minecraft -> minecraft.screen.onFilesDrop(files));
    }

    private static Path photo(Path file) throws IOException {
        BufferedImage image = new BufferedImage(1600, 900, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new Color(120, 170, 220));
        graphics.fillRect(0, 0, 1600, 500);
        graphics.setColor(new Color(90, 140, 70));
        graphics.fillRect(0, 500, 1600, 400);
        graphics.setColor(new Color(250, 220, 120));
        graphics.fillOval(1200, 80, 220, 220);
        graphics.setColor(new Color(110, 70, 45));
        graphics.fillRect(400, 350, 420, 300);
        graphics.dispose();
        ImageIO.write(image, "jpg", file.toFile());
        return file;
    }
}
