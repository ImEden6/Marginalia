package com.mervyn.marginalia.core;

public record Curl(float[] x, float[] scale, float[] shade) {

    private static final float LEAD = 0.6F;
    private static final float EYE = 900;

    public static Curl of(float progress, boolean forward, int width, int strips) {
        float eased = progress * progress * (3 - 2 * progress);
        float[] x = new float[strips + 1];
        float[] scale = new float[strips + 1];
        float[] shade = new float[strips];
        float step = (float) width / strips;
        float flat = 0;
        float height = 0;
        scale[0] = 1;
        for (int i = 0; i < strips; i++) {
            float reach = (i + 0.5F) / strips;
            float turned = Math.clamp(eased * (1 + LEAD) - LEAD * (1 - reach), 0, 1);
            double angle = Math.PI * (forward ? turned : 1 - turned);
            shade[i] = Math.clamp((float) Math.sin(angle), 0, 1);
            flat += (float) Math.cos(angle) * step;
            height += shade[i] * step;
            scale[i + 1] = 1 + height / EYE;
            x[i + 1] = flat * scale[i + 1];
        }
        return new Curl(x, scale, shade);
    }
}
