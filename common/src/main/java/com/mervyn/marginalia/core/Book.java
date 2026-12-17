package com.mervyn.marginalia.core;

import java.util.List;

public record Book(Line title, List<String> chapters, boolean giveOnFirstJoin, boolean keepOnDeath, boolean quickOpen, boolean teamProgress, boolean teamRewards, String coverColour, String patch) {
}
