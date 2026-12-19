package com.mervyn.marginalia.ftb;

import java.util.Locale;

public enum Loss {
    CHAPTER_HIDDEN, NOT_IN_GAME, TASK, FILTER, TASK_DATA, TASK_ANY, TASK_OPTIONAL, TASK_ORDER,
    REWARD, REWARD_DATA, REWARD_BONUS, TABLE_ENTRY, COMMAND,
    NEEDS_ANY, NEEDS_STARTED, NEEDS_GONE,
    QUEST_HIDDEN, REPEATABLE, OPTIONAL,
    TOO_TALL, PICTURE, TEXT_KEY, CLICKABLE, GRAPH;

    public String key() {
        return "marginalia.import." + name().toLowerCase(Locale.ROOT);
    }
}
