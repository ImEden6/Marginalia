package com.mervyn.marginalia.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public record QuestProgress(Map<String, Integer> counts, Map<String, Integer> starts, boolean complete, Set<String> claimed, Map<String, String> picks,
                            Set<UUID> together, int times, long finishedAt) {

    public static final QuestProgress EMPTY = new QuestProgress(Map.of(), Map.of(), false, Set.of(), Map.of(), Set.of(), 0, 0);

    public int count(String objective) {
        return counts.getOrDefault(objective, 0);
    }

    public boolean isDone(Quest quest, String objective) {
        return complete || count(objective) >= quest.objectives().get(objective).count();
    }

    public boolean everComplete() {
        return complete || times > 0;
    }

    public float fraction(Quest quest) {
        return complete ? 1 : (float) quest.objectives().entrySet().stream()
                .mapToDouble(entry -> Math.min(1, (double) count(entry.getKey()) / entry.getValue().count()))
                .average().orElse(0);
    }

    public QuestProgress count(Map<String, Integer> counts) {
        return new QuestProgress(Map.copyOf(counts), starts, complete, claimed, picks, together, times, finishedAt);
    }

    public QuestProgress fill(Quest quest, Set<String> done) {
        Map<String, Integer> all = new HashMap<>(counts);
        done.forEach(name -> all.merge(name, quest.objectives().get(name).count(), Math::max));
        return count(all);
    }

    public QuestProgress start(String objective, int value) {
        Map<String, Integer> all = new HashMap<>(starts);
        all.put(objective, value);
        return new QuestProgress(counts, Map.copyOf(all), complete, claimed, picks, together, times, finishedAt);
    }

    public QuestProgress finish(Quest quest, Set<UUID> together, long now) {
        Map<String, Integer> all = new HashMap<>();
        quest.objectives().forEach((name, objective) -> all.put(name, objective.count()));
        return new QuestProgress(Map.copyOf(all), starts, true, claimed, picks, Set.copyOf(together), times + 1, now);
    }

    public boolean canClaim(Quest quest) {
        return complete && !claimed.containsAll(quest.rewards().keySet());
    }

    public QuestProgress claim(Quest quest, Map<String, String> picks) {
        Set<String> all = new HashSet<>(claimed);
        all.addAll(quest.rewards().keySet());
        return new QuestProgress(counts, starts, complete, Set.copyOf(all), Map.copyOf(picks), together, times, finishedAt);
    }

    public boolean isRepeatable(Quest quest) {
        return quest.rules().repeatable() && complete && !canClaim(quest);
    }

    public long repeatableIn(Quest quest, long now) {
        return Math.max(0, finishedAt + quest.rules().cooldown() - now);
    }

    public QuestProgress again() {
        return new QuestProgress(Map.of(), Map.of(), false, Set.of(), Map.of(), Set.of(), Math.max(1, times), finishedAt);
    }
}
