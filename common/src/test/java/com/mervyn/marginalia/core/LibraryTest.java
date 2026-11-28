package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LibraryTest {

    private static final Reward REWARD = new Reward() {
    };
    private static final Quest LOGS = new Quest(Line.EMPTY, Map.of("logs", () -> 8), Map.of("axe", REWARD));

    private static Spread spread(String id, Widget... widgets) {
        return new Spread(id, List.of(widgets), List.of());
    }

    private static Library library(Spread... spreads) {
        return new Library(
                Map.of("a:book", new Book(Line.EMPTY, List.of("a:one"))),
                Map.of("a:one", new Chapter(Line.EMPTY, "", Map.of("logs", LOGS), List.of(spreads))));
    }

    @Test
    void contentsStartWithTheIndex() {
        Library library = library(spread("x"), spread("y"));
        Contents contents = Contents.of(library, library.books().get("a:book"), 2);
        assertEquals(4, contents.size());
        assertEquals(0, contents.find(PageRef.INDEX));
        assertEquals(3, contents.find(PageRef.parse("#y", "a:one")));
        assertEquals(2, contents.find(PageRef.parse("a:one", "")));
        assertEquals(-1, contents.find(PageRef.parse("#gone", "a:one")));
    }

    @Test
    void reportsWhatIsBroken() {
        assertEquals(List.of(), library(spread("x", new Widget.QuestEntry("logs"), new Widget.Text(new Line("[go](#x) [home](index)", false)))).problems());
        List<String> problems = library(
                spread("x", new Widget.QuestEntry("stone")),
                spread("x", new Widget.Text(new Line("[go](#nowhere)", false)))).problems();
        assertEquals(3, problems.size());
        assertEquals(1, new Library(Map.of("b", new Book(Line.EMPTY, List.of("missing"))), Map.of()).problems().size());
    }

    @Test
    void findsQuestsById() {
        assertEquals(LOGS, library().quest("a:one#logs"));
        assertNull(library().quest("a:one#stone"));
        assertNull(library().quest("a:two#logs"));
        assertNull(library().quest("nonsense"));
    }

    @Test
    void progressCompletesOnceAndClaimsOnce() {
        QuestProgress seven = QuestProgress.EMPTY.count(LOGS, Map.of("logs", 7));
        assertFalse(seven.complete());
        assertFalse(seven.canClaim(LOGS));
        QuestProgress eight = seven.count(LOGS, Map.of("logs", 8));
        assertTrue(eight.canClaim(LOGS));
        assertTrue(eight.count(LOGS, Map.of()).complete());
        QuestProgress claimed = eight.claim(LOGS);
        assertFalse(claimed.canClaim(LOGS));
        assertEquals(Set.of("axe"), claimed.claimed());
    }

    @Test
    void curlStartsAndEndsFlat() {
        Curl start = Curl.of(0, true, 144, 24);
        Curl end = Curl.of(1, true, 144, 24);
        assertEquals(144, start.x()[24], 0.01F);
        assertEquals(-144, end.x()[24], 0.01F);
        assertEquals(-144, Curl.of(0, false, 144, 24).x()[24], 0.01F);
    }

    @Test
    void curlShadeStaysInRange() {
        for (float progress = 0; progress <= 1; progress += 0.001F) {
            for (boolean forward : new boolean[]{true, false}) {
                for (float shade : Curl.of(progress, forward, 144, 24).shade()) {
                    assertTrue(shade >= 0 && shade <= 1, "shade " + shade + " at " + progress);
                }
            }
        }
    }
}
