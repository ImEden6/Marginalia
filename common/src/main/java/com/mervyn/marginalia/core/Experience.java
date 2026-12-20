package com.mervyn.marginalia.core;

public record Experience(int level, int points) {

    public static int toNextLevel(int level) {
        return level >= 30 ? 112 + (level - 30) * 9 : level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
    }

    public static Experience of(int level, float progress) {
        return new Experience(level, Math.round(progress * toNextLevel(level)));
    }

    public int worth(int most) {
        long sum = points;
        for (int below = level - 1; below >= 0 && sum < most; below--) {
            sum += toNextLevel(below);
        }
        return (int) Math.min(most, sum);
    }

    public Experience without(int taken) {
        int left = level;
        int rest = points - taken;
        while (rest < 0) {
            left--;
            rest += toNextLevel(left);
        }
        return new Experience(left, rest);
    }
}
