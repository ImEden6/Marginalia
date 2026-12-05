package com.mervyn.marginalia.core;

import com.mervyn.marginalia.core.PageTurner.Sound;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PageTurnerTest {

    private final PageTurner turner = new PageTurner(40, 10, 190);

    private void settleOn(int spread) {
        turner.advance(1000);
        assertTrue(turner.isStill());
        assertEquals(spread, turner.target());
        assertEquals(spread, turner.nearSpread());
        assertEquals(spread, turner.farSpread());
    }

    @Test
    void turnsOnePageInItsDuration() {
        turner.next();
        assertEquals(Sound.TURN, turner.advance(5));
        assertEquals(Sound.NONE, turner.advance(170));
        assertEquals(1, turner.leaves().size());
        turner.advance(15);
        settleOn(11);
    }

    @Test
    void goingBackMidTurnReversesTheSameLeaf() {
        turner.next();
        turner.advance(100);
        float reached = turner.leaves().getFirst().progress();
        turner.previous();
        assertEquals(10, turner.target());
        assertEquals(Sound.NONE, turner.advance(20));
        assertEquals(1, turner.leaves().size());
        assertTrue(turner.leaves().getFirst().progress() < reached);
        turner.next();
        assertEquals(11, turner.target());
        settleOn(11);
    }

    @Test
    void quickInputPutsSeveralLeavesInTheAir() {
        turner.next();
        turner.next();
        turner.next();
        turner.advance(120);
        assertEquals(3, turner.leaves().size());
        assertEquals(10, turner.nearSpread());
        assertEquals(13, turner.farSpread());
        turner.previous();
        settleOn(12);
    }

    @Test
    void extraInputIsDropped() {
        for (int i = 0; i < 20; i++) {
            turner.next();
        }
        settleOn(13);
    }

    @Test
    void stopsAtBothCovers() {
        turner.goTo(99);
        settleOn(39);
        turner.next();
        assertEquals(Sound.NONE, turner.advance(10));
        turner.goTo(-3);
        settleOn(0);
    }

    @Test
    void longJumpsRiffle() {
        turner.goTo(30);
        assertEquals(Sound.RIFFLE, turner.advance(5));
        assertFalse(turner.leaves().getFirst().isBlank(true));
        assertTrue(turner.leaves().getFirst().isBlank(false));
        turner.advance(450);
        settleOn(30);
    }

    @Test
    void jumpingTheOtherWayMidTurnLandsWhereAsked() {
        turner.goTo(30);
        turner.advance(100);
        turner.goTo(2);
        assertEquals(2, turner.target());
        settleOn(2);
    }

    @Test
    void neverSkipsOrLosesASpread() {
        Random random = new Random(4);
        for (int i = 0; i < 20000; i++) {
            switch (random.nextInt(10)) {
                case 0 -> turner.next();
                case 1 -> turner.previous();
                case 2 -> turner.goTo(random.nextInt(40));
                case 3 -> turner.grab(random.nextBoolean() ? 1 : -1);
                case 4 -> turner.hold(random.nextFloat());
                case 5 -> turner.letGo();
                case 6 -> turner.push();
                default -> {
                }
            }
            turner.advance(random.nextInt(60));
            int at = turner.nearSpread();
            int direction = 0;
            for (Leaf leaf : turner.leaves()) {
                assertEquals(at, leaf.from());
                assertTrue(direction == 0 || direction == leaf.direction());
                direction = leaf.direction();
                at = leaf.to();
            }
            assertEquals(at, turner.farSpread());
            if (random.nextInt(20) == 0) {
                turner.letGo();
                settleOn(turner.target());
            }
        }
    }

    @Test
    void zeroDurationTurnsAtOnce() {
        PageTurner instant = new PageTurner(20, 0, 0);
        assertEquals(Sound.NONE, instant.advance(16));
        instant.next();
        assertEquals(1, instant.target());
        assertEquals(Sound.TURN, instant.advance(16));
        instant.goTo(15);
        assertTrue(instant.isStill());
        assertEquals(15, instant.nearSpread());
    }

    @Test
    void aHeldPageStaysWhereTheHandIs() {
        assertTrue(turner.grab(1));
        turner.hold(Curl.UPRIGHT - 0.05F);
        turner.advance(1000);
        assertEquals(Curl.UPRIGHT - 0.05F, turner.leaves().getFirst().progress(), 0.01F);
        assertFalse(turner.isStill());
        assertFalse(turner.isReadable());
        turner.letGo();
        settleOn(10);
    }

    @Test
    void lettingGoPastTheMiddleTurnsThePage() {
        turner.grab(-1);
        turner.hold(Curl.UPRIGHT + 0.05F);
        turner.advance(1000);
        turner.letGo();
        settleOn(9);
    }

    @Test
    void theMiddleIsWhereThePageStandsUpright() {
        assertEquals(0, Curl.of(Curl.UPRIGHT, true, 144, 24).x()[24], 1);
    }

    @Test
    void aFlickBeatsTheMiddle() {
        turner.grab(1);
        turner.hold(0.3F);
        turner.advance(20);
        turner.letGo();
        settleOn(11);
        turner.grab(1);
        turner.hold(0.9F);
        turner.advance(1000);
        turner.hold(0.6F);
        turner.advance(20);
        turner.letGo();
        settleOn(11);
    }

    @Test
    void aHeldPageMakesItsSoundGoingOver() {
        turner.grab(1);
        turner.hold(0.3F);
        assertEquals(Sound.NONE, turner.advance(500));
        turner.hold(0.8F);
        assertEquals(Sound.TURN, turner.advance(500));
        assertEquals(Sound.NONE, turner.advance(500));
    }

    @Test
    void aPushTurnsThePageAndSoundsOnce() {
        turner.grab(1);
        turner.advance(50);
        turner.push();
        assertEquals(Sound.TURN, turner.advance(5));
        assertEquals(Sound.NONE, turner.advance(500));
        settleOn(11);
    }

    @Test
    void nothingToGrabPastTheCovers() {
        turner.goTo(0);
        settleOn(0);
        assertFalse(turner.grab(-1));
        assertTrue(turner.grab(1));
        turner.goTo(3);
        settleOn(3);
    }
}
