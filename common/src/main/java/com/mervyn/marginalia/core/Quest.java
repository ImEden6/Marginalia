package com.mervyn.marginalia.core;

import java.util.List;
import java.util.Map;

public record Quest(Line title, List<String> requires, Map<String, Objective> objectives, Map<String, Reward> rewards) {
}
