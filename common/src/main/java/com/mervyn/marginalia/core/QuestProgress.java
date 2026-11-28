package com.mervyn.marginalia.core;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public record QuestProgress(Map<String, Integer> counts, boolean complete, Set<String> claimed) {

    public static final QuestProgress EMPTY = new QuestProgress(Map.of(), false, Set.of());

    public int count(String objective) {
        return counts.getOrDefault(objective, 0);
    }

    public QuestProgress count(Quest quest, Map<String, Integer> counts) {
        boolean done = quest.objectives().entrySet().stream()
                .allMatch(entry -> counts.getOrDefault(entry.getKey(), 0) >= entry.getValue().count());
        return new QuestProgress(Map.copyOf(counts), complete || done, claimed);
    }

    public boolean canClaim(Quest quest) {
        return complete && !claimed.containsAll(quest.rewards().keySet());
    }

    public QuestProgress claim(Quest quest) {
        Set<String> all = new HashSet<>(claimed);
        all.addAll(quest.rewards().keySet());
        return new QuestProgress(counts, complete, Set.copyOf(all));
    }
}
