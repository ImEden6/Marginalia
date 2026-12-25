package com.mervyn.marginalia.core;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TeamworkTest {

    private static final String ID = "a:one#logs";
    private static final Quest QUEST = new Quest(Line.EMPTY, List.of(), Map.of("logs", () -> 8), Map.of("axe", new Reward() {
    }));
    private static final UUID ANN = new UUID(0, 1);
    private static final UUID BEN = new UUID(0, 2);
    private static final UUID CAT = new UUID(0, 3);

    private final Map<UUID, QuestProgress> saved = new HashMap<>();
    private final Teamwork teamwork = new Teamwork(new Teamwork.Records() {
        @Override
        public QuestProgress get(UUID player, String quest) {
            return saved.getOrDefault(player, QuestProgress.EMPTY);
        }

        @Override
        public void put(UUID player, String quest, QuestProgress progress) {
            saved.put(player, progress);
        }
    });

    private void has(UUID player, int logs) {
        saved.put(player, QuestProgress.EMPTY.count(Map.of("logs", logs)));
    }

    private int sees(UUID player, UUID... team) {
        return teamwork.seenBy(player, Set.of(team), ID, QUEST).count("logs");
    }

    private boolean canClaim(UUID player) {
        return saved.getOrDefault(player, QuestProgress.EMPTY).canClaim(QUEST);
    }

    @Test
    void countsAddUpAndDropWhenSomeoneLeaves() {
        has(ANN, 5);
        has(BEN, 2);
        assertEquals(7, sees(ANN, ANN, BEN));
        assertEquals(7, sees(CAT, ANN, BEN, CAT));
        assertEquals(5, sees(ANN, ANN));
        teamwork.finishIfDone(Set.of(ANN, BEN), ID, QUEST, 0);
        assertFalse(saved.get(ANN).complete());
    }

    @Test
    void aFullBoxStaysFullWhileTheRestIsMissing() {
        Quest two = new Quest(Line.EMPTY, List.of(), Map.of("logs", () -> 8, "planks", () -> 4), Map.of());
        has(ANN, 5);
        has(BEN, 3);
        teamwork.finishIfDone(Set.of(ANN, BEN), ID, two, 0);
        assertFalse(saved.get(ANN).complete());
        assertEquals(8, saved.get(ANN).count("logs"));
        assertEquals(8, saved.get(BEN).count("logs"));
        assertEquals(0, saved.get(ANN).count("planks"));
    }

    @Test
    void finishingTogetherCountsForEveryone() {
        has(ANN, 5);
        has(BEN, 5);
        assertEquals(8, sees(ANN, ANN, BEN, CAT));
        teamwork.finishIfDone(Set.of(ANN, BEN, CAT), ID, QUEST, 0);
        assertTrue(canClaim(ANN) && canClaim(BEN) && canClaim(CAT));
        assertEquals(8, sees(CAT, CAT));
    }

    @Test
    void everyoneClaimsTheirOwnReward() {
        has(ANN, 8);
        teamwork.finishIfDone(Set.of(ANN, BEN), ID, QUEST, 0);
        teamwork.claim(ANN, ID, QUEST, Map.of(), false);
        assertFalse(canClaim(ANN));
        assertTrue(canClaim(BEN));
    }

    @Test
    void oneRewardForTheTeamIsGoneForWhoeverLeft() {
        has(ANN, 8);
        teamwork.finishIfDone(Set.of(ANN, BEN), ID, QUEST, 0);
        teamwork.claim(BEN, ID, QUEST, Map.of(), true);
        assertFalse(canClaim(ANN) || canClaim(BEN));
    }

    @Test
    void newcomersGetTheTickButNotTheReward() {
        has(ANN, 8);
        teamwork.finishIfDone(Set.of(ANN), ID, QUEST, 0);
        teamwork.join(CAT, Set.of(ANN), ID, QUEST);
        assertTrue(saved.get(CAT).complete());
        assertFalse(canClaim(CAT));
        assertTrue(canClaim(ANN));
    }

    @Test
    void joiningNeverTakesAwayAnEarnedReward() {
        has(ANN, 8);
        teamwork.finishIfDone(Set.of(ANN), ID, QUEST, 0);
        has(CAT, 8);
        teamwork.finishIfDone(Set.of(CAT), ID, QUEST, 0);
        teamwork.join(CAT, Set.of(ANN), ID, QUEST);
        assertTrue(canClaim(CAT));
        teamwork.claim(CAT, ID, QUEST, Map.of(), true);
        assertTrue(canClaim(ANN));
    }

    @Test
    void someoneWhoFinishedEarlierDoesNotFinishItForTheRest() {
        has(ANN, 8);
        teamwork.finishIfDone(Set.of(ANN), ID, QUEST, 0);
        has(BEN, 3);
        assertEquals(3, sees(BEN, ANN, BEN));
        teamwork.finishIfDone(Set.of(ANN, BEN), ID, QUEST, 0);
        assertFalse(saved.get(BEN).complete());
    }
}
