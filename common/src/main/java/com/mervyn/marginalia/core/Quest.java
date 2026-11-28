package com.mervyn.marginalia.core;

import java.util.Map;

public record Quest(Line title, Map<String, Objective> objectives, Map<String, Reward> rewards) {
}
