package com.mervyn.marginalia.core;

import java.util.List;
import java.util.Map;

public record Quest(Line title, List<String> requires, Rules rules, Map<String, Objective> objectives, Map<String, Reward> rewards) {

    public enum Hidden {
        NEVER, UNTIL_UNLOCKED, UNTIL_COMPLETE
    }

    public record Rules(int requiresCount, boolean optional, Hidden hidden, boolean earlyProgress, boolean repeatable, int cooldown) {

        public static final int ALL = Integer.MAX_VALUE;
        public static final Rules NONE = new Rules(ALL, false, Hidden.NEVER, false, false, 0);

        Rules unlocked() {
            return new Rules(ALL, optional, Hidden.NEVER, false, repeatable, cooldown);
        }
    }

    public Quest(Line title, List<String> requires, Map<String, Objective> objectives, Map<String, Reward> rewards) {
        this(title, requires, Rules.NONE, objectives, rewards);
    }
}
