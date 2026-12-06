package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpeningTest {

    private final Opening opening = new Opening();

    @Test
    void startsClosedAndTakesItsTime() {
        assertEquals(0, opening.move(true, 5000, 300));
        float halfway = opening.move(true, 5150, 300);
        assertEquals(0.5F, halfway, 0.001F);
        assertEquals(1, opening.move(true, 5400, 300));
    }

    @Test
    void turnsBackHalfway() {
        opening.move(true, 5000, 300);
        opening.move(true, 5150, 300);
        assertTrue(opening.move(false, 5200, 300) < 0.5F);
        assertEquals(0, opening.move(false, 5400, 300));
    }

    @Test
    void isInstantWithReducedMotion() {
        assertEquals(1, opening.move(true, 5000, 0));
        assertEquals(0, opening.move(false, 5001, 0));
    }
}
