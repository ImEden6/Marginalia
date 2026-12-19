package com.mervyn.marginalia.core;

public record Patch(String item, Spot at, int size) {

    public static final int COVER_WIDTH = 20;
    public static final int COVER_HEIGHT = 30;
    public static final int SMALLEST = 6;
    public static final int LARGEST = 16;
    public static final Patch NONE = new Patch("", new Spot(0, 13), 10);

    public boolean fits() {
        return at.x() >= 0 && at.y() >= 0 && at.x() + size <= COVER_WIDTH && at.y() + size <= COVER_HEIGHT;
    }

    public Spot movedTo(int x, int y) {
        return new Spot(Math.clamp(x, 0, COVER_WIDTH - size), Math.clamp(y, 0, COVER_HEIGHT - size));
    }

    public int resizedTo(int size) {
        return Math.clamp(size, SMALLEST, Math.min(LARGEST, Math.min(COVER_WIDTH - at.x(), COVER_HEIGHT - at.y())));
    }
}
