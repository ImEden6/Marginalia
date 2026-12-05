package com.mervyn.marginalia.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public record QuestProgress(Map<String, Integer> counts, Map<String, Integer> starts, boolean complete, Set<String> claimed) {

    public static final QuestProgress EMPTY = new QuestProgress(Map.of(), Map.of(), false, Set.of());

    public int count(String objective) {
        return counts.getOrDefault(objective, 0);
    }

    public boolean isDone(Quest quest, String objective) {
        return complete || count(objective) >= quest.objectives().get(objective).count();
    }

    public float fraction(Quest quest) {
        return complete ? 1 : (float) quest.objectives().entrySet().stream()
                .mapToDouble(entry -> Math.min(1, (double) count(entry.getKey()) / entry.getValue().count()))
                .average().orElse(0);
    }

    public QuestProgress count(Quest quest, Map<String, Integer> counts) {
        boolean done = quest.objectives().entrySet().stream()
                .allMatch(entry -> counts.getOrDefault(entry.getKey(), 0) >= entry.getValue().count());
        return new QuestProgress(Map.copyOf(counts), starts, complete || done, claimed);
    }

    public QuestProgress start(String objective, int value) {
        Map<String, Integer> all = new HashMap<>(starts);
        all.put(objective, value);
        return new QuestProgress(counts, Map.copyOf(all), complete, claimed);
    }

    public QuestProgress finish(Quest quest) {
        Map<String, Integer> all = new HashMap<>();
        quest.objectives().forEach((name, objective) -> all.put(name, objective.count()));
        return count(quest, all);
    }

    public boolean canClaim(Quest quest) {
        return complete && !claimed.containsAll(quest.rewards().keySet());
    }

    public QuestProgress claim(Quest quest) {
        Set<String> all = new HashSet<>(claimed);
        all.addAll(quest.rewards().keySet());
        return new QuestProgress(counts, starts, complete, Set.copyOf(all));
    }
}
