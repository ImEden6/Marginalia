package com.mervyn.marginalia.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class PageTurner {

    public enum Sound {
        NONE, TURN, RIFFLE
    }

    public static final int USUAL_MILLIS = 190;
    private static final int GAP = 45;
    private static final int QUICK_GAP = 30;
    private static final int QUICKEST_GAP = 25;
    private static final int LONG_RIFFLE = 6;
    private static final int RIFFLE_LEAF = 220;
    private static final int RIFFLE_DISTANCE = 4;
    private static final int MOST_LEAVES = 7;
    private static final int LONGEST_QUEUE = 3;
    private static final float SLICE = 5;

    private record Launch(Leaf leaf, float gap, Sound sound) {
    }

    private final int millis;
    private final float pace;
    private final List<Leaf> leaves = new ArrayList<>();
    private final Deque<Launch> waiting = new ArrayDeque<>();
    private int spreads;
    private int resting;
    private float sinceLaunch = Float.MAX_VALUE;
    private boolean rustle;

    public PageTurner(int spreads, int start, int millis) {
        this.spreads = spreads;
        this.millis = millis;
        pace = (float) millis / USUAL_MILLIS;
        resting = clamp(start);
    }

    public void next() {
        step(1);
    }

    public void previous() {
        step(-1);
    }

    public boolean grab(int direction) {
        boolean free = waiting.isEmpty() && (leaves.isEmpty() || !leaves.getLast().isReturning() && !isHeld() && leaves.getFirst().direction() == direction);
        int from = target();
        int to = clamp(from + direction);
        if (!free || millis == 0 || from == to) {
            return false;
        }
        leaves.add(Leaf.held(from, to, millis));
        sinceLaunch = 0;
        return true;
    }

    public void hold(float progress) {
        if (isHeld()) {
            leaves.getLast().hold(progress);
        }
    }

    public void letGo() {
        if (isHeld()) {
            leaves.getLast().letGo();
        }
    }

    public void push() {
        if (isHeld()) {
            leaves.getLast().push();
            rustle = true;
        }
    }

    public boolean isHeld() {
        return !leaves.isEmpty() && leaves.getLast().isHeld();
    }

    private void step(int direction) {
        letGo();
        if (!waiting.isEmpty() && waiting.getLast().leaf.direction() != direction) {
            waiting.clear();
            if (leaves.isEmpty() || leaves.getFirst().direction() == direction) {
                return;
            }
        }
        if (waiting.isEmpty() && !leaves.isEmpty()) {
            boolean back = leaves.getFirst().direction() != direction;
            Leaf leaf = back ? leaves.reversed().stream().filter(candidate -> !candidate.isReturning()).findFirst().orElse(null)
                    : leaves.stream().filter(Leaf::isReturning).findFirst().orElse(null);
            if (leaf != null) {
                leaf.turnBack(back);
                leaves.forEach(Leaf::fillIn);
                return;
            }
        }
        int target = target();
        int next = clamp(target + direction);
        if (next != target && waiting.size() < LONGEST_QUEUE) {
            turn(target, next);
        }
    }

    public void goTo(int spread) {
        letGo();
        int wanted = clamp(spread);
        waiting.clear();
        int start = target();
        int distance = Math.abs(wanted - start);
        if (distance >= RIFFLE_DISTANCE && millis > 0) {
            riffle(start, wanted, Math.min(MOST_LEAVES, RIFFLE_DISTANCE + (distance - RIFFLE_DISTANCE) / 4));
            return;
        }
        int direction = Integer.signum(wanted - start);
        for (int at = start; at != wanted; at += direction) {
            turn(at, at + direction);
        }
    }

    private void turn(int from, int to) {
        if (millis == 0) {
            resting = to;
            rustle = true;
        } else {
            waiting.add(new Launch(new Leaf(from, to, millis, false, false), GAP * pace, Sound.TURN));
        }
    }

    private void riffle(int from, int to, int count) {
        for (int i = 0; i < count; i++) {
            int start = from + (to - from) * i / count;
            int end = from + (to - from) * (i + 1) / count;
            int gap = i <= 1 || i == count - 1 ? GAP : count >= LONG_RIFFLE && i > 2 && i < count - 2 ? QUICKEST_GAP : QUICK_GAP;
            waiting.add(new Launch(new Leaf(start, end, RIFFLE_LEAF * pace, i > 0, i < count - 1), gap * pace, i == 0 ? Sound.RIFFLE : Sound.NONE));
        }
    }

    public void reset(int spreads, int spread) {
        this.spreads = spreads;
        resting = clamp(spread);
        leaves.clear();
        waiting.clear();
    }

    public Sound advance(float elapsed) {
        Sound sound = rustle ? Sound.TURN : Sound.NONE;
        rustle = false;
        for (float left = elapsed; left > 0; left -= SLICE) {
            Sound launched = slice(Math.min(left, SLICE));
            if (launched != Sound.NONE) {
                sound = launched;
            }
        }
        return sound;
    }

    private Sound slice(float elapsed) {
        boolean blocked = !waiting.isEmpty() && !leaves.isEmpty()
                && (leaves.getLast().isReturning() || leaves.getFirst().direction() != waiting.getFirst().leaf.direction());
        leaves.forEach(leaf -> leaf.move(elapsed, blocked ? 2 : leaf.isReturning() ? 1.25F : 1));
        Sound sound = leaves.stream().anyMatch(Leaf::flopped) ? Sound.TURN : Sound.NONE;
        while (!leaves.isEmpty() && leaves.getFirst().isDown()) {
            resting = leaves.removeFirst().end();
        }
        while (!leaves.isEmpty() && leaves.getLast().isReturning() && leaves.getLast().isDown()) {
            leaves.removeLast();
        }
        sinceLaunch += elapsed;
        if (waiting.isEmpty() || blocked && !leaves.isEmpty() || sinceLaunch < waiting.getFirst().gap) {
            return sound;
        }
        Launch launch = waiting.removeFirst();
        leaves.add(launch.leaf);
        sinceLaunch = 0;
        return launch.sound;
    }

    private int clamp(int spread) {
        return Math.clamp(spread, 0, Math.max(0, spreads - 1));
    }

    public List<Leaf> leaves() {
        return leaves;
    }

    public int nearSpread() {
        return leaves.isEmpty() ? resting : leaves.getFirst().from();
    }

    public int farSpread() {
        return leaves.isEmpty() ? resting : leaves.getLast().to();
    }

    public boolean startsForward() {
        return leaves.isEmpty() || leaves.getFirst().isForward();
    }

    public int target() {
        if (!waiting.isEmpty()) {
            return waiting.getLast().leaf.to();
        }
        return leaves.reversed().stream().filter(leaf -> !leaf.isReturning()).findFirst().map(Leaf::to).orElse(nearSpread());
    }

    public boolean canRepeat() {
        return sinceLaunch >= 2 * GAP * pace;
    }

    public boolean isStill() {
        return leaves.isEmpty() && waiting.isEmpty();
    }

    public boolean isReadable() {
        return waiting.isEmpty() && leaves.stream().allMatch(Leaf::isNearlyDown);
    }
}
