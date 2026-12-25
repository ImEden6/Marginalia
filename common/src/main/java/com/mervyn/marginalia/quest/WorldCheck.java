package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Quest;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.List;

public class WorldCheck {

    public static List<String> problems(Library library, MinecraftServer server) {
        List<String> problems = new ArrayList<>();
        for (String id : library.questIds()) {
            Quest quest = library.quest(id);
            quest.objectives().values().forEach(objective -> ((TrackedObjective) objective).problem(server).ifPresent(problem -> problems.add("quest " + id + " " + problem)));
            quest.rewards().values().forEach(reward -> ((GivenReward) reward).problem(server).ifPresent(problem -> problems.add("quest " + id + " " + problem)));
            if (quest.rules().repeatable() && quest.rules().cooldown() == 0 && !quest.rewards().isEmpty()
                    && quest.objectives().values().stream().allMatch(objective -> ((TrackedObjective) objective).staysDone())) {
                problems.add("quest " + id + " can be repeated for its rewards without end, because nothing is used up and it has no cooldown");
            }
        }
        return problems;
    }
}
