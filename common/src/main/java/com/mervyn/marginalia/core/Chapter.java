package com.mervyn.marginalia.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record Chapter(Line title, String icon, String tabColour, Map<String, Quest> quests, List<Spread> spreads) {

    public Chapter unlocked() {
        Map<String, Quest> open = new LinkedHashMap<>();
        quests.forEach((name, quest) -> open.put(name, new Quest(quest.title(), List.of(), quest.rules().unlocked(), quest.objectives(), quest.rewards())));
        return new Chapter(title, icon, tabColour, open, spreads);
    }
}
