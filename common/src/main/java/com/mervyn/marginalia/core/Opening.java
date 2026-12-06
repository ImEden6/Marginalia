package com.mervyn.marginalia.core;

public class Opening {

    private float progress;
    private long last;

    public float move(boolean open, long now, int millis) {
        float step = millis == 0 ? 1 : last == 0 ? 0 : (float) (now - last) / millis;
        last = now;
        progress = Math.clamp(progress + (open ? step : -step), 0, 1);
        return progress * progress * (3 - 2 * progress);
    }
}
