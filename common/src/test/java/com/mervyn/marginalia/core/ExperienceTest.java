package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExperienceTest {

    @Test
    void addsUpLikeVanilla() {
        assertEquals(7, new Experience(1, 0).worth(Integer.MAX_VALUE));
        assertEquals(315, new Experience(15, 0).worth(Integer.MAX_VALUE));
        assertEquals(1395, new Experience(30, 0).worth(Integer.MAX_VALUE));
        assertEquals(1507, new Experience(31, 0).worth(Integer.MAX_VALUE));
    }

    @Test
    void readsHalfABar() {
        assertEquals(new Experience(30, 56), Experience.of(30, 0.5F));
    }

    @Test
    void neverCountsMoreThanAsked() {
        assertEquals(100, new Experience(30, 5).worth(100));
        assertEquals(Integer.MAX_VALUE, new Experience(100_000, 0).worth(Integer.MAX_VALUE));
    }

    @Test
    void takingPointsLeavesTheRest() {
        for (int level : new int[]{0, 1, 14, 15, 16, 29, 30, 31, 200}) {
            Experience before = new Experience(level, Experience.toNextLevel(level) - 1);
            int worth = before.worth(Integer.MAX_VALUE);
            for (int taken : new int[]{0, 1, worth / 2, worth}) {
                Experience after = before.without(taken);
                assertEquals(worth - taken, after.worth(Integer.MAX_VALUE));
                assertEquals(after, Experience.of(after.level(), (float) after.points() / Experience.toNextLevel(after.level())));
            }
        }
    }
}
