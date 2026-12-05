package com.mervyn.marginalia.core;

public class Leaf {

    private static final float START = 0.06F;
    private static final float FOLLOW = 30;
    private static final float FLICK = 0.002F;

    private final int from;
    private final int to;
    private final float millis;
    private boolean blankFront;
    private boolean blankBack;
    private boolean returning;
    private float progress = START;
    private boolean byHand;
    private boolean held;
    private float wanted;
    private float speed;
    private boolean flopped;

    Leaf(int from, int to, float millis, boolean blankFront, boolean blankBack) {
        this.from = from;
        this.to = to;
        this.millis = millis;
        this.blankFront = blankFront;
        this.blankBack = blankBack;
    }

    static Leaf held(int from, int to, float millis) {
        Leaf leaf = new Leaf(from, to, millis, false, false);
        leaf.progress = 0;
        leaf.wanted = START;
        leaf.byHand = true;
        leaf.held = true;
        return leaf;
    }

    void move(float elapsed, float pace) {
        float before = progress;
        if (held) {
            progress += (wanted - progress) * (1 - (float) Math.exp(-elapsed / FOLLOW));
            speed = (progress - before) / elapsed;
        } else {
            progress = Math.clamp(progress + (returning ? -elapsed : elapsed) * pace / millis, 0, 1);
        }
        flopped = byHand && before < Curl.UPRIGHT != progress < Curl.UPRIGHT;
    }

    void hold(float wanted) {
        this.wanted = Math.clamp(wanted, 0, 1);
    }

    void letGo() {
        held = false;
        returning = Math.abs(speed) > FLICK ? speed < 0 : progress < Curl.UPRIGHT;
    }

    void push() {
        held = false;
        byHand = false;
    }

    boolean isHeld() {
        return held;
    }

    boolean flopped() {
        return flopped;
    }

    void turnBack(boolean returning) {
        this.returning = returning;
    }

    void fillIn() {
        blankFront = false;
        blankBack = false;
    }

    boolean isDown() {
        return !held && progress == (returning ? 0 : 1);
    }

    boolean isNearlyDown() {
        return !held && (returning ? progress <= 0.25F : progress >= 0.75F);
    }

    int end() {
        return returning ? from : to;
    }

    int direction() {
        return Integer.signum(to - from);
    }

    boolean isReturning() {
        return returning;
    }

    public int from() {
        return from;
    }

    public int to() {
        return to;
    }

    public float progress() {
        return progress;
    }

    public boolean isForward() {
        return to > from;
    }

    public int before() {
        return Math.min(from, to);
    }

    public int after() {
        return Math.max(from, to);
    }

    public boolean isBlank(boolean rightPage) {
        return rightPage == isForward() ? blankFront : blankBack;
    }
}
