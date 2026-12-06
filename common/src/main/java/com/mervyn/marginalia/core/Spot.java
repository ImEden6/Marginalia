package com.mervyn.marginalia.core;

public record Spot(int x, int y) {

    public static final int PAGE_WIDTH = 144;
    public static final int PAGE_HEIGHT = 184;
    public static final int TEXT_WIDTH = 116;
    public static final int OVERHANG = 10;
    private static final int EDGE = 4;

    public Spot on(boolean right, int width, int height) {
        return new Spot(
                right ? Math.clamp(x, 0, PAGE_WIDTH + OVERHANG - width) : Math.clamp(x, -OVERHANG, PAGE_WIDTH - width),
                Math.clamp(y, EDGE, Math.max(EDGE, PAGE_HEIGHT - EDGE - height)));
    }

    public int overhang(boolean right, int width) {
        return Math.max(0, right ? x + width - PAGE_WIDTH : -x);
    }
}
