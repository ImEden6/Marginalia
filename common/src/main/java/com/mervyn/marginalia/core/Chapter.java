package com.mervyn.marginalia.core;

import java.util.List;
import java.util.Map;

public record Chapter(Line title, String icon, Map<String, Quest> quests, List<Spread> spreads) {
}
