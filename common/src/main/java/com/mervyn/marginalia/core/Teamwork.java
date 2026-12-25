package com.mervyn.marginalia.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record Teamwork(Records records) {

    public interface Records {

        QuestProgress get(UUID player, String quest);

        void put(UUID player, String quest, QuestProgress progress);
    }

    public QuestProgress seenBy(UUID player, Set<UUID> team, String id, Quest quest) {
        QuestProgress own = records.get(player, id);
        return own.complete() ? own : own.count(sum(working(team, id), id, quest));
    }

    private Set<UUID> working(Set<UUID> team, String id) {
        return team.stream().filter(member -> !records.get(member, id).complete()).collect(Collectors.toUnmodifiableSet());
    }

    private Map<String, Integer> sum(Set<UUID> working, String id, Quest quest) {
        List<QuestProgress> parts = working.stream().map(member -> records.get(member, id)).toList();
        Map<String, Integer> sums = new HashMap<>();
        quest.objectives().forEach((name, objective) -> {
            long sum = parts.stream().mapToLong(part -> part.count(name)).sum();
            if (sum > 0) {
                sums.put(name, (int) Math.min(objective.count(), sum));
            }
        });
        return sums;
    }

    public void finishIfDone(Set<UUID> team, String id, Quest quest, long now) {
        Set<UUID> working = working(team, id);
        Map<String, Integer> sums = sum(working, id, quest);
        Set<String> done = quest.objectives().keySet().stream()
                .filter(name -> sums.getOrDefault(name, 0) >= quest.objectives().get(name).count()).collect(Collectors.toSet());
        if (done.size() == quest.objectives().size()) {
            working.forEach(member -> records.put(member, id, records.get(member, id).finish(quest, working, now)));
        } else {
            working.forEach(member -> keep(member, id, records.get(member, id).fill(quest, done)));
        }
    }

    private void keep(UUID member, String id, QuestProgress filled) {
        if (!filled.equals(records.get(member, id))) {
            records.put(member, id, filled);
        }
    }

    public void claim(UUID player, String id, Quest quest, Map<String, String> picks, boolean oneForAll) {
        Set<UUID> claimers = new HashSet<>(Set.of(player));
        if (oneForAll) {
            claimers.addAll(records.get(player, id).together());
        }
        claimers.stream().filter(member -> records.get(member, id).complete())
                .forEach(member -> records.put(member, id, records.get(member, id).claim(quest, picks)));
    }

    public void join(UUID newcomer, Set<UUID> team, String id, Quest quest) {
        QuestProgress own = records.get(newcomer, id);
        if (!own.everComplete()) {
            team.stream().map(member -> records.get(member, id)).filter(QuestProgress::complete).findFirst()
                    .ifPresent(theirs -> records.put(newcomer, id, own.finish(quest, Set.of(), theirs.finishedAt()).claim(quest, theirs.picks())));
        }
    }
}
