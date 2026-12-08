package com.mervyn.marginalia.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public record Pencil(int dark, int soft, int light) {

    private static final int SOLID = 128;
    private static final int COLOUR_ALPHA = 0xD8;
    private static final float MOST_LINES = 0.08F;
    private static final int FAINTEST_LINE = 45;
    private static final int SHORTEST_LINE = 4;
    private static final float MOST_SHADE = 0.35F;
    private static final float SHADE_STEP = 0.06F;
    private static final float ALWAYS_SHADED = 0.2F;

    public record Picture(int[] pixels, int width, int height) {

        int at(int x, int y) {
            return x < 0 || y < 0 || x >= width || y >= height ? 0 : pixels[y * width + x];
        }

        boolean isSolid(int x, int y) {
            return at(x, y) >>> 24 >= SOLID;
        }

        public boolean touchesEdge() {
            for (int i = 0; i < Math.max(width, height); i++) {
                if (isSolid(i, 0) || isSolid(i, height - 1) || isSolid(0, i) || isSolid(width - 1, i)) {
                    return true;
                }
            }
            return false;
        }

        public Picture fitInto(int boxWidth, int boxHeight) {
            int left = width;
            int top = height;
            int right = 0;
            int bottom = 0;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (isSolid(x, y)) {
                        left = Math.min(left, x);
                        top = Math.min(top, y);
                        right = Math.max(right, x + 1);
                        bottom = Math.max(bottom, y + 1);
                    }
                }
            }
            Picture fitted = new Picture(new int[boxWidth * boxHeight], boxWidth, boxHeight);
            if (right <= left) {
                return fitted;
            }
            float step = Math.max((float) (right - left) / boxWidth, (float) (bottom - top) / boxHeight);
            float fromX = (left + right - step * boxWidth) / 2;
            float fromY = (top + bottom - step * boxHeight) / 2;
            for (int y = 0; y < boxHeight; y++) {
                for (int x = 0; x < boxWidth; x++) {
                    fitted.pixels[y * boxWidth + x] = average(fromX + x * step, fromY + y * step, step);
                }
            }
            return fitted;
        }

        private int average(float fromX, float fromY, float size) {
            int alpha = 0;
            int red = 0;
            int green = 0;
            int blue = 0;
            int samples = 0;
            for (int y = Math.round(fromY); y < Math.max(Math.round(fromY) + 1, Math.round(fromY + size)); y++) {
                for (int x = Math.round(fromX); x < Math.max(Math.round(fromX) + 1, Math.round(fromX + size)); x++) {
                    int colour = at(x, y);
                    alpha += colour >>> 24;
                    red += colour >> 16 & 0xFF;
                    green += colour >> 8 & 0xFF;
                    blue += colour & 0xFF;
                    samples++;
                }
            }
            return alpha == 0 ? 0 : alpha / samples << 24 | unmixed(red, alpha) << 16 | unmixed(green, alpha) << 8 | unmixed(blue, alpha);
        }

        private static int unmixed(int colour, int alpha) {
            return Math.min(0xFF, colour * 0xFF / alpha);
        }
    }

    public Picture sketch(Picture from, boolean coloured) {
        boolean[] lines = innerLines(from);
        float[] tones = tones(from);
        float shade = shade(tones);
        int[] drawn = new int[from.pixels.length];
        for (int y = 0; y < from.height; y++) {
            for (int x = 0; x < from.width; x++) {
                if (from.isSolid(x, y)) {
                    int i = y * from.width + x;
                    int colour = from.pixels[i];
                    int line = isOutline(from, x, y) ? (x / 4 + y / 4) % 6 == 0 ? soft : dark
                            : lines[i] ? soft
                            : tones[i] <= shade && (x + y) % 4 == 0 ? light : 0;
                    boolean showsLine = line != 0 && (!coloured || brightness(line) < brightness(colour));
                    drawn[i] = showsLine ? 0xFF000000 | line : coloured ? COLOUR_ALPHA << 24 | colour & 0xFFFFFF : 0;
                }
            }
        }
        return new Picture(drawn, from.width, from.height);
    }

    private static boolean isOutline(Picture from, int x, int y) {
        return !from.isSolid(x - 1, y) || !from.isSolid(x + 1, y) || !from.isSolid(x, y - 1) || !from.isSolid(x, y + 1);
    }

    private static boolean[] innerLines(Picture from) {
        int[] jumps = new int[from.pixels.length];
        Arrays.fill(jumps, -1);
        for (int y = 0; y < from.height; y++) {
            for (int x = 0; x < from.width; x++) {
                if (from.isSolid(x, y) && !isOutline(from, x, y)) {
                    jumps[y * from.width + x] = Math.max(difference(from.at(x, y), from.at(x + 1, y)), difference(from.at(x, y), from.at(x, y + 1)));
                }
            }
        }
        int[] sorted = Arrays.stream(jumps).filter(jump -> jump >= 0).sorted().toArray();
        boolean[] lines = new boolean[jumps.length];
        if (sorted.length == 0) {
            return lines;
        }
        int cut = Math.max(FAINTEST_LINE, sorted[sorted.length - 1 - (int) (sorted.length * MOST_LINES)]);
        for (int i = 0; i < jumps.length; i++) {
            lines[i] = jumps[i] > cut;
        }
        dropSpecks(lines, from.width);
        return lines;
    }

    private static void dropSpecks(boolean[] lines, int width) {
        boolean[] seen = new boolean[lines.length];
        for (int start = 0; start < lines.length; start++) {
            if (!lines[start] || seen[start]) {
                continue;
            }
            List<Integer> run = new ArrayList<>(List.of(start));
            seen[start] = true;
            for (int next = 0; next < run.size(); next++) {
                int x = run.get(next) % width;
                int y = run.get(next) / width;
                for (int j = Math.max(0, y - 1); j <= Math.min(lines.length / width - 1, y + 1); j++) {
                    for (int i = Math.max(0, x - 1); i <= Math.min(width - 1, x + 1); i++) {
                        int near = j * width + i;
                        if (lines[near] && !seen[near]) {
                            seen[near] = true;
                            run.add(near);
                        }
                    }
                }
            }
            if (run.size() < SHORTEST_LINE) {
                run.forEach(i -> lines[i] = false);
            }
        }
    }

    private static float[] tones(Picture from) {
        float[] tones = new float[from.pixels.length];
        Arrays.fill(tones, Float.NaN);
        for (int y = 0; y < from.height; y++) {
            for (int x = 0; x < from.width; x++) {
                if (from.isSolid(x, y)) {
                    float total = 0;
                    int count = 0;
                    for (int j = y - 1; j <= y + 1; j++) {
                        for (int i = x - 1; i <= x + 1; i++) {
                            if (from.isSolid(i, j)) {
                                total += brightness(from.at(i, j));
                                count++;
                            }
                        }
                    }
                    tones[y * from.width + x] = total / count;
                }
            }
        }
        return tones;
    }

    private static float shade(float[] tones) {
        float[] sorted = tones.clone();
        Arrays.sort(sorted);
        int count = 0;
        while (count < sorted.length && !Float.isNaN(sorted[count])) {
            count++;
        }
        return count == 0 ? 0 : Math.max(ALWAYS_SHADED, Math.min(sorted[(int) (count * MOST_SHADE)], sorted[count / 2] - SHADE_STEP));
    }

    private static int difference(int one, int other) {
        return Math.abs((one >> 16 & 0xFF) - (other >> 16 & 0xFF)) + Math.abs((one >> 8 & 0xFF) - (other >> 8 & 0xFF)) + Math.abs((one & 0xFF) - (other & 0xFF));
    }

    private static float brightness(int colour) {
        return ((colour >> 16 & 0xFF) * 0.299F + (colour >> 8 & 0xFF) * 0.587F + (colour & 0xFF) * 0.114F) / 0xFF;
    }
}
