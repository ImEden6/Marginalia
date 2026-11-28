package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.core.Reward;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.network.BooksPayload;
import com.mervyn.marginalia.network.ChapterPayload;
import com.mervyn.marginalia.network.ClaimPayload;
import com.mervyn.marginalia.network.HandInPayload;
import com.mervyn.marginalia.network.ProgressPayload;
import com.mervyn.marginalia.platform.Services;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;

public class QuestEvents {

    private static final int CHECK_INTERVAL = 20;

    public static void sync(ServerPlayer player) {
        BookFiles.Loaded loaded = BookFiles.loaded();
        Services.NETWORK.toPlayer(player, new BooksPayload(loaded.books(), loaded.chapters().size()));
        loaded.chapters().forEach((id, json) -> Services.NETWORK.toPlayer(player, new ChapterPayload(id, json)));
        MinecraftServer server = player.level().getServer();
        Services.NETWORK.toPlayer(player, new ProgressPayload(QuestSavedData.of(server).all(player.getUUID()), true));
        if (!loaded.problems().isEmpty() && server.getPlayerList().isOp(player.nameAndId())) {
            player.sendSystemMessage(Component.translatable("marginalia.problems", loaded.problems().size(), loaded.problems().getFirst())
                    .withStyle(ChatFormatting.RED));
        }
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % CHECK_INTERVAL == 0) {
            server.getPlayerList().getPlayers().forEach(QuestEvents::check);
        }
    }

    private static void check(ServerPlayer player) {
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        Map<String, QuestProgress> changes = new HashMap<>();
        BookFiles.loaded().library().chapters().forEach((chapter, content) -> content.quests().forEach((name, quest) -> {
            String id = Library.questId(chapter, name);
            QuestProgress before = data.get(player.getUUID(), id);
            if (before.complete()) {
                return;
            }
            Map<String, Integer> counts = new HashMap<>();
            quest.objectives().forEach((key, objective) -> counts.put(key, ((TrackedObjective) objective).measure(player, before.count(key))));
            counts.values().removeIf(count -> count == 0);
            QuestProgress after = before.count(quest, counts);
            if (!after.equals(before)) {
                changes.put(id, after);
            }
        }));
        save(player, data, changes);
    }

    public static void handIn(ServerPlayer player, HandInPayload payload) {
        Quest quest = BookFiles.loaded().library().quest(payload.quest());
        if (quest == null || !(quest.objectives().get(payload.objective()) instanceof TrackedObjective objective) || !JournalItem.isCarriedBy(player)) {
            return;
        }
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        QuestProgress before = data.get(player.getUUID(), payload.quest());
        if (before.complete()) {
            return;
        }
        Map<String, Integer> counts = new HashMap<>(before.counts());
        counts.put(payload.objective(), objective.handIn(player, before.count(payload.objective())));
        save(player, data, Map.of(payload.quest(), before.count(quest, counts)));
    }

    public static void claim(ServerPlayer player, ClaimPayload payload) {
        Quest quest = BookFiles.loaded().library().quest(payload.quest());
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        QuestProgress before = data.get(player.getUUID(), payload.quest());
        if (quest == null || !before.canClaim(quest) || !JournalItem.isCarriedBy(player)) {
            return;
        }
        save(player, data, Map.of(payload.quest(), before.claim(quest)));
        for (Map.Entry<String, Reward> reward : quest.rewards().entrySet()) {
            if (!before.claimed().contains(reward.getKey())) {
                ((GivenReward) reward.getValue()).give(player);
            }
        }
    }

    private static void save(ServerPlayer player, QuestSavedData data, Map<String, QuestProgress> changes) {
        if (!changes.isEmpty()) {
            changes.forEach((quest, progress) -> data.put(player.getUUID(), quest, progress));
            Services.NETWORK.toPlayer(player, new ProgressPayload(changes, false));
        }
    }
}
