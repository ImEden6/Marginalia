package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Pencil;
import com.mervyn.marginalia.core.Widget;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

public class LiveSketch {

    private record Key(Widget.Subject subject, Identifier id, int turn, int width, int height) {
    }

    private static final float FURTHEST = 1 / 16F;
    private static final Map<Key, LiveSketch> SKETCHES = new HashMap<>();
    private static LiveSketch drawing;

    private final Key key;
    private final Identifier pencilled;
    private final Identifier coloured;
    private boolean ready;
    private boolean failed;
    private float zoom;

    private LiveSketch(Key key) {
        this.key = key;
        pencilled = Constants.id("sketch/" + SKETCHES.size() + "/pencil");
        coloured = Constants.id("sketch/" + SKETCHES.size() + "/colour");
    }

    public static LiveSketch of(Widget.Sketch sketch) {
        return SKETCHES.computeIfAbsent(new Key(sketch.subject(), Identifier.parse(sketch.id()), sketch.turn(), sketch.width(), sketch.height()), LiveSketch::new);
    }

    static void forget() {
        drawing = null;
        SKETCHES.values().forEach(sketch -> {
            sketch.ready = false;
            sketch.failed = false;
        });
    }

    public Identifier pencilled() {
        return pencilled;
    }

    public Identifier coloured() {
        return coloured;
    }

    public boolean isReady() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ready && !failed && drawing == null && minecraft.getOverlay() == null) {
            drawing = this;
            zoom = 1;
            minecraft.schedule(this::pose);
        }
        return ready;
    }

    private void pose() {
        attempt(() -> {
            switch (key.subject) {
                case ITEM -> SketchCamera.item(new ItemStack(BuiltInRegistries.ITEM.getValue(key.id)), zoom, this::draw);
                case ENTITY -> SketchCamera.entity(BuiltInRegistries.ENTITY_TYPE.getValue(key.id), key.turn, zoom, this::draw);
            }
        });
    }

    private void draw(Pencil.Picture seen) {
        attempt(() -> {
            if (seen.touchesEdge() && zoom > FURTHEST) {
                zoom /= 2;
                Minecraft.getInstance().schedule(this::pose);
                return;
            }
            Pencil.Picture fitted = seen.fitInto(key.width, key.height);
            Pencil pencil = Ink.ink().pencil();
            register(pencilled, pencil.sketch(fitted, false));
            register(coloured, pencil.sketch(fitted, true));
            ready = true;
            drawing = null;
        });
    }

    private void attempt(Runnable step) {
        if (drawing != this) {
            return;
        }
        try {
            step.run();
        } catch (Exception e) {
            Constants.LOG.error("Could not sketch {}", key.id, e);
            failed = true;
            drawing = null;
        }
    }

    private static void register(Identifier id, Pencil.Picture picture) {
        NativeImage image = new NativeImage(picture.width(), picture.height(), false);
        for (int i = 0; i < picture.pixels().length; i++) {
            image.setPixel(i % picture.width(), i / picture.width(), picture.pixels()[i]);
        }
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
    }
}
