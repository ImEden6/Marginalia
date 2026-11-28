package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageTurnerTest {

    private final PageTurner turner = new PageTurner(5, 1, 100);

    @Test
    void turnsOnePageInItsDuration() {
        turner.next();
        assertTrue(turner.advance(50));
        assertEquals(1, turner.from());
        assertEquals(0.5F, turner.progress(), 0.001F);
        assertFalse(turner.advance(50));
        assertEquals(2, turner.from());
        assertTrue(turner.settled());
    }

    @Test
    void goingBackMidTurnReversesTheSameLeaf() {
        turner.next();
        turner.advance(60);
        turner.previous();
        assertFalse(turner.advance(20));
        assertEquals(2, turner.to());
        assertEquals(0.4F, turner.progress(), 0.001F);
        turner.advance(40);
        assertEquals(1, turner.from());
        assertTrue(turner.settled());
    }

    @Test
    void queuedTurnsFinishFasterAndSoundOnceEach() {
        turner.next();
        assertTrue(turner.advance(50));
        turner.next();
        turner.next();
        assertFalse(turner.advance(24));
        assertTrue(turner.advance(2));
        assertEquals(2, turner.from());
        assertEquals(4, turner.to());
        turner.advance(100);
        assertEquals(4, turner.from());
    }

    @Test
    void stopsAtBothCovers() {
        turner.goTo(99);
        turner.advance(1000);
        assertEquals(4, turner.from());
        turner.next();
        assertFalse(turner.advance(10));
        turner.goTo(-3);
        turner.advance(1000);
        assertEquals(0, turner.from());
    }

    @Test
    void hoveringLiftsTheCornerAndLetsGoAgain() {
        turner.hover(1);
        assertFalse(turner.advance(500));
        float lifted = turner.progress();
        assertTrue(lifted > 0 && lifted < 0.5F);
        assertTrue(turner.settled());
        turner.hover(0);
        turner.advance(500);
        assertEquals(0, turner.progress());
        assertEquals(1, turner.to());
    }

    @Test
    void liftedCornerCarriesIntoTheTurn() {
        turner.hover(1);
        turner.advance(500);
        turner.goTo(3);
        assertTrue(turner.advance(10));
        assertEquals(3, turner.to());
        turner.advance(100);
        assertEquals(3, turner.from());
    }

    @Test
    void zeroDurationTurnsAtOnce() {
        PageTurner instant = new PageTurner(5, 0, 0);
        instant.hover(1);
        assertFalse(instant.advance(16));
        assertEquals(0, instant.progress());
        instant.next();
        assertTrue(instant.advance(16));
        assertEquals(1, instant.from());
        assertTrue(instant.settled());
    }
}
