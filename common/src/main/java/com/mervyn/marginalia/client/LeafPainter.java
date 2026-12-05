package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Curl;
import com.mervyn.marginalia.core.Leaf;
import com.mervyn.marginalia.core.Spot;
import net.minecraft.resources.Identifier;

import java.util.Comparator;
import java.util.List;

public class LeafPainter {

    private static final Identifier SHADE = Constants.id("book/shade");
    private static final Identifier SHADOW_LEFT = Constants.id("book/shadow_left");
    private static final Identifier SHADOW_RIGHT = Constants.id("book/shadow_right");
    private static final Identifier GHOST_LEFT = Constants.id("book/page_ghost_left");
    private static final Identifier GHOST_RIGHT = Constants.id("book/page_ghost_right");
    static final int STRIPS = 24;
    private static final int SHADOW = 24;
    private static final float UPRIGHT = 0.45F;

    public interface PagePainter {

        void draw(int spread, boolean right);
    }

    private record Bent(Leaf leaf, Curl curl) {
    }

    private final PageCanvas canvas;
    private final int spine;
    private final int top;
    private final int screenHeight;
    private final PagePainter pages;

    public LeafPainter(PageCanvas canvas, int spine, int top, int screenHeight, PagePainter pages) {
        this.canvas = canvas;
        this.spine = spine;
        this.top = top;
        this.screenHeight = screenHeight;
        this.pages = pages;
    }

    public void draw(List<Leaf> leaves) {
        int strips = leaves.size() > 1 ? STRIPS / 2 : STRIPS;
        List<Bent> bent = leaves.stream()
                .sorted(Comparator.comparingDouble(leaf -> -Math.abs(leaf.progress() - UPRIGHT)))
                .map(leaf -> new Bent(leaf, Curl.of(leaf.progress(), leaf.isForward(), Page.WIDTH, strips)))
                .toList();
        drawShadow(bent);
        bent.forEach(this::drawLeaf);
    }

    private void drawLeaf(Bent bent) {
        Curl curl = bent.curl;
        int strips = curl.shade().length;
        float step = (float) Page.WIDTH / strips;
        for (int i = 0; i < strips; i++) {
            boolean front = curl.x()[i + 1] >= curl.x()[i];
            float from = spine + Math.min(curl.x()[i], curl.x()[i + 1]);
            float to = spine + Math.max(curl.x()[i], curl.x()[i + 1]);
            int clipLeft = Math.round(from);
            int clipRight = Math.round(to);
            if (clipLeft == clipRight) {
                continue;
            }
            float scale = (curl.scale()[i] + curl.scale()[i + 1]) / 2;
            float squeeze = (to - from) / step;
            float source = front ? i * step : Page.WIDTH - (i + 1) * step;
            if (i == strips - 1) {
                int hanging = Math.round(Spot.OVERHANG * squeeze);
                clipLeft -= front ? 0 : hanging;
                clipRight += front ? hanging : 0;
            }
            canvas.clip(clipLeft, 0, clipRight, screenHeight);
            canvas.push();
            canvas.move(from - source * squeeze, top + Page.HEIGHT / 2F * (1 - scale));
            canvas.stretch(squeeze, scale);
            if (bent.leaf.isBlank(front)) {
                canvas.sprite(front ? GHOST_RIGHT : GHOST_LEFT, 0, 0, Page.WIDTH, Page.HEIGHT);
            } else {
                pages.draw(front ? bent.leaf.before() : bent.leaf.after(), front);
            }
            canvas.sprite(SHADE, 0, 0, Page.WIDTH, Page.HEIGHT, Math.round(curl.shade()[i] * 4) / 4F * 0.36F);
            canvas.pop();
            canvas.unclip();
        }
    }

    private void drawShadow(List<Bent> leaves) {
        int far = spine;
        int near = spine;
        for (Bent bent : leaves) {
            for (float x : bent.curl.x()) {
                far = Math.max(far, Math.round(spine + x));
                near = Math.min(near, Math.round(spine + x));
            }
        }
        int right = Math.min(SHADOW, spine + Page.WIDTH - far);
        if (right > 0) {
            canvas.sprite(SHADOW_RIGHT, far, top, right, Page.HEIGHT, 0.6F);
        }
        int left = Math.min(SHADOW, near - (spine - Page.WIDTH));
        if (left > 0 && near < spine) {
            canvas.sprite(SHADOW_LEFT, near - left, top, left, Page.HEIGHT, 0.6F);
        }
    }
}
