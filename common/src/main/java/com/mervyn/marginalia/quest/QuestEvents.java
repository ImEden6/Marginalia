package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Objective;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.core.Reward;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.item.JournalNotes;
import com.mervyn.marginalia.network.BooksPayload;
import com.mervyn.marginalia.network.ChapterPayload;
import com.mervyn.marginalia.network.ClaimPayload;
import com.mervyn.marginalia.network.ClickPayload;
import com.mervyn.marginalia.network.ProgressPayload;
import com.mervyn.marginalia.platform.Services;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;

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
            server.getPlayerList().getPlayers().forEach(player -> {
                JournalNotes.giveBack(player);
                giveNewBooks(player);
                check(player);
            });
        }
    }

    private static void giveNewBooks(ServerPlayer player) {
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        BookFiles.loaded().library().books().forEach((id, book) -> {
            if (book.giveOnFirstJoin() && data.isFirstTime(player.getUUID(), id)) {
                Pockets.give(player, JournalItem.of(id));
            }
        });
    }

    private static boolean isUnlocked(ServerPlayer player, QuestSavedData data, String quest) {
        return BookFiles.loaded().library().unlocked(quest, required -> data.get(player.getUUID(), required));
    }

    private static void check(ServerPlayer player) {
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        Map<String, QuestProgress> changes = new HashMap<>();
        Library library = BookFiles.loaded().library();
        library.chapters().forEach((chapter, content) -> content.quests().forEach((name, quest) -> {
            String id = Library.questId(chapter, name);
            QuestProgress before = data.get(player.getUUID(), id);
            if (before.complete() || !isUnlocked(player, data, id)) {
                return;
            }
            QuestProgress started = before;
            for (Map.Entry<String, Objective> entry : quest.objectives().entrySet()) {
                OptionalInt start = started.starts().containsKey(entry.getKey()) ? OptionalInt.empty() : ((TrackedObjective) entry.getValue()).start(player);
                if (start.isPresent()) {
                    started = started.start(entry.getKey(), start.getAsInt());
                }
            }
            Map<String, Integer> starts = started.starts();
            Map<String, Integer> counts = new HashMap<>();
            quest.objectives().forEach((key, objective) -> counts.put(key, ((TrackedObjective) objective).measure(player, starts.getOrDefault(key, 0), before.count(key))));
            counts.values().removeIf(count -> count == 0);
            QuestProgress after = started.count(quest, counts);
            if (!after.equals(before)) {
                changes.put(id, after);
            }
        }));
        save(player, data, changes);
    }

    public static void click(ServerPlayer player, ClickPayload payload) {
        Quest quest = BookFiles.loaded().library().quest(payload.quest());
        if (quest == null || !(quest.objectives().get(payload.objective()) instanceof TrackedObjective objective) || !JournalItem.isCarriedBy(player)) {
            return;
        }
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        QuestProgress before = data.get(player.getUUID(), payload.quest());
        if (before.complete() || !isUnlocked(player, data, payload.quest())) {
            return;
        }
        Map<String, Integer> counts = new HashMap<>(before.counts());
        counts.put(payload.objective(), objective.click(player, before.count(payload.objective())));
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

    public static void finish(ServerPlayer player, String id) {
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        save(player, data, Map.of(id, data.get(player.getUUID(), id).finish(BookFiles.loaded().library().quest(id))));
    }

    public static void forget(ServerPlayer player, String id) {
        QuestSavedData.of(player.level().getServer()).forget(player.getUUID(), id);
        Services.NETWORK.toPlayer(player, new ProgressPayload(Map.of(id, QuestProgress.EMPTY), false));
    }

    private static void save(ServerPlayer player, QuestSavedData data, Map<String, QuestProgress> changes) {
        if (!changes.isEmpty()) {
            changes.forEach((quest, progress) -> data.put(player.getUUID(), quest, progress));
            Services.NETWORK.toPlayer(player, new ProgressPayload(changes, false));
        }
    }
}
