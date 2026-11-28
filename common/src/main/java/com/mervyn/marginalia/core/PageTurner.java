package com.mervyn.marginalia.core;

public class PageTurner {

    private static final float PEEL = 0.2F;

    private final int millis;
    private int spreads;
    private int from;
    private int to;
    private int target;
    private int hover;
    private float progress;
    private boolean moving;

    public PageTurner(int spreads, int start, int millis) {
        this.spreads = spreads;
        this.millis = millis;
        from = to = target = clamp(start);
    }

    public void next() {
        goTo(target + 1);
    }

    public void previous() {
        goTo(target - 1);
    }

    public void goTo(int spread) {
        target = clamp(spread);
    }

    public void hover(int direction) {
        hover = millis == 0 ? 0 : direction;
    }

    public void reset(int spreads, int spread) {
        this.spreads = spreads;
        from = to = target = clamp(spread);
        progress = 0;
        moving = false;
    }

    public boolean advance(float elapsed) {
        boolean started = false;
        float left = elapsed;
        while (left > 0) {
            if (from == to) {
                int next = target != from ? target : clamp(from + hover);
                if (next == from) {
                    return started;
                }
                to = next;
            }
            boolean turning = turning();
            if (turning && progress <= PEEL && to != target) {
                to = target;
            }
            float goal = turning ? 1 : hover == direction() && target == from ? PEEL : 0;
            if (progress == goal) {
                if (goal == PEEL) {
                    return started;
                }
                to = from;
                continue;
            }
            if (turning && !moving) {
                started = true;
            }
            moving = turning || moving && progress > PEEL;
            float speed = millis == 0 ? Float.POSITIVE_INFINITY : (to == target || target == from ? 1F : 2F) / millis;
            float distance = Math.abs(goal - progress);
            float needed = distance / speed;
            if (needed > left) {
                progress += Math.signum(goal - progress) * left * speed;
                return started;
            }
            left -= needed;
            progress = goal;
            if (goal == 1) {
                from = to;
                progress = 0;
                moving = false;
            }
        }
        return started;
    }

    private boolean turning() {
        return target != from && Integer.signum(target - from) == direction();
    }

    private int direction() {
        return Integer.signum(to - from);
    }

    private int clamp(int spread) {
        return Math.clamp(spread, 0, Math.max(0, spreads - 1));
    }

    public int from() {
        return from;
    }

    public int to() {
        return to;
    }

    public int target() {
        return target;
    }

    public float progress() {
        return progress;
    }

    public boolean settled() {
        return target == from && progress <= PEEL;
    }
}
