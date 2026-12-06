package com.mervyn.marginalia.core;

public record Curl(float[] x, float[] scale, float[] shade) {

    public static final int STRIPS = 24;
    private static final float EYE = 900;
    static final float UPRIGHT = progressAt(0, 1, 1, STRIPS);

    public static Curl of(float progress, boolean forward, int width, int strips) {
        float[] x = new float[strips + 1];
        float[] scale = new float[strips + 1];
        float[] shade = new float[strips];
        float step = (float) width / strips;
        float flat = 0;
        float height = 0;
        scale[0] = 1;
        for (int i = 0; i < strips; i++) {
            float turned = turned(progress, 1 - (i + 0.5F) / strips);
            double angle = Math.PI * (forward ? turned : 1 - turned);
            shade[i] = Math.clamp((float) Math.sin(angle), 0, 1);
            flat += (float) Math.cos(angle) * step;
            height += shade[i] * step;
            scale[i + 1] = 1 + height / EYE;
            x[i + 1] = flat * scale[i + 1];
        }
        return new Curl(x, scale, shade);
    }

    public static float progressAt(float x, float reach, int width, int strips) {
        int at = Math.round(reach * strips);
        float low = 0;
        float high = 1;
        for (int i = 0; i < 12; i++) {
            float middle = (low + high) / 2;
            if (of(middle, true, width, strips).x[at] > x) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private static float turned(float progress, float inner) {
        float start = 0.35F * inner;
        float end = 1 - 0.45F * inner;
        float part = Math.clamp((progress - start) / (end - start), 0, 1);
        double belly = 0.1 * Math.sin(2 * Math.PI * inner) * Math.pow(Math.sin(Math.PI * progress), 2);
        return (float) Math.clamp(1 - Math.pow(1 - part, 1.6) - belly, 0, 1);
    }
}
