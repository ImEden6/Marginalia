package com.mervyn.marginalia.ftb;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

public class Report {

    private final Map<Loss, Set<String>> losses = new EnumMap<>(Loss.class);

    public void add(Loss loss, String where) {
        losses.computeIfAbsent(loss, kind -> new LinkedHashSet<>()).add(where);
    }

    public void add(Loss loss, String where, String what) {
        add(loss, what.isEmpty() ? where : where + ": " + what);
    }

    public int size() {
        return losses.values().stream().mapToInt(Set::size).sum();
    }

    public int count(Loss loss) {
        return losses.getOrDefault(loss, Set.of()).size();
    }

    public String write(UnaryOperator<String> translate) {
        StringBuilder text = new StringBuilder();
        losses.forEach((loss, places) -> {
            text.append(translate.apply(loss.key())).append(" (").append(places.size()).append(")\n");
            places.forEach(place -> text.append("  ").append(place.replace('\n', ' ')).append('\n'));
            text.append('\n');
        });
        return text.toString();
    }
}
