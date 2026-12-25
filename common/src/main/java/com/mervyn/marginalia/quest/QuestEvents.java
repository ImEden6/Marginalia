package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Objective;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.core.Reward;
import com.mervyn.marginalia.core.Teamwork;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.item.JournalItem;
import com.mervyn.marginalia.item.JournalNotes;
import com.mervyn.marginalia.network.BooksPayload;
import com.mervyn.marginalia.network.ChapterPayload;
import com.mervyn.marginalia.network.ClaimPayload;
import com.mervyn.marginalia.network.ClickPayload;
import com.mervyn.marginalia.network.NothingPayload;
import com.mervyn.marginalia.network.ProgressPayload;
import com.mervyn.marginalia.network.RepeatPayload;
import com.mervyn.marginalia.platform.Services;
import com.mervyn.marginalia.team.ServerConfig;
import com.mervyn.marginalia.team.Teams;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class QuestEvents {

    private static final int CHECK_INTERVAL = 20;
    private static final int INVENTORY_INTERVAL = 5;
    private static final Map<UUID, Map<String, QuestProgress>> SHOWN = new HashMap<>();
    private static final Map<UUID, ClickPayload> CHOSEN = new HashMap<>();
    private static final Map<UUID, Integer> INVENTORIES = new HashMap<>();

    private interface QuestVisitor {

        void visit(String id, Quest quest, Set<UUID> sharers);
    }

    private static void sendBooks(ServerPlayer player) {
        BookFiles.Loaded loaded = BookFiles.loaded();
        Services.NETWORK.toPlayer(player, new BooksPayload(loaded.books(), loaded.chapters().size()));
        loaded.chapters().forEach((id, json) -> Services.NETWORK.toPlayer(player, new ChapterPayload(id, json)));
    }

    public static void booksChanged(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(player -> {
            sendBooks(player);
            refresh(player);
        });
    }

    public static void sync(ServerPlayer player) {
        BookFiles.Loaded loaded = BookFiles.loaded();
        sendBooks(player);
        SHOWN.put(player.getUUID(), seen(player));
        Services.NETWORK.toPlayer(player, new ProgressPayload(SHOWN.get(player.getUUID()), true));
        report(player, "marginalia.problems", loaded.problems());
    }

    public static void reportProblems(MinecraftServer server, List<String> problems) {
        server.getPlayerList().getPlayers().forEach(player -> report(player, "marginalia.problems.changed", problems));
    }

    private static void report(ServerPlayer player, String message, List<String> problems) {
        if (!problems.isEmpty() && player.level().getServer().getPlayerList().isOp(player.nameAndId())) {
            player.sendSystemMessage(Component.translatable(message, problems.size(), problems.getFirst()).withStyle(ChatFormatting.RED));
        }
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % CHECK_INTERVAL == 0) {
            server.getPlayerList().getPlayers().forEach(player -> {
                JournalNotes.giveBack(player);
                giveNewBooks(player);
                noticeTeam(player);
                measure(player);
            });
            server.getPlayerList().getPlayers().forEach(QuestEvents::finishQuests);
            server.getPlayerList().getPlayers().forEach(player -> {
                refresh(player);
                JournalNotes.wear(player, quest -> SHOWN.get(player.getUUID()).getOrDefault(quest, QuestProgress.EMPTY));
            });
        } else if (server.getTickCount() % INVENTORY_INTERVAL == 0) {
            server.getPlayerList().getPlayers().stream().filter(QuestEvents::hasNewItems).forEach(QuestEvents::measure);
        }
    }

    private static boolean hasNewItems(ServerPlayer player) {
        int changes = player.getInventory().getTimesChanged();
        return !Objects.equals(INVENTORIES.put(player.getUUID(), changes), changes);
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

    private static void forEachQuest(ServerPlayer player, QuestVisitor visitor) {
        Library library = BookFiles.loaded().library();
        Set<UUID> alone = Set.of(player.getUUID());
        Set<UUID> team = Teams.of(player.level().getServer(), player.getUUID()).map(Teams.Team::members).orElse(alone);
        library.chapters().forEach((chapter, content) -> {
            Book book = library.bookWith(chapter);
            Set<UUID> sharers = book != null && ServerConfig.sharesProgress(book) ? team : alone;
            content.quests().forEach((name, quest) -> visitor.visit(Library.questId(chapter, name), quest, sharers));
        });
    }

    private static void noticeTeam(ServerPlayer player) {
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        Teams.Team team = Teams.of(player.level().getServer(), player.getUUID()).orElse(null);
        UUID id = team == null ? null : team.id();
        if (Objects.equals(id, data.team(player.getUUID()))) {
            return;
        }
        if (team != null) {
            Set<UUID> before = team.members().stream().filter(member -> id.equals(data.team(member))).collect(Collectors.toSet());
            forEachQuest(player, (quest, content, sharers) -> {
                if (sharers.size() > 1) {
                    new Teamwork(data).join(player.getUUID(), before, quest, content);
                }
            });
        }
        data.setTeam(player.getUUID(), id);
    }

    public static void measure(ServerPlayer player) {
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        forEachQuest(player, (id, quest, sharers) -> {
            QuestProgress before = data.get(player.getUUID(), id);
            if (before.complete()) {
                return;
            }
            boolean unlocked = isUnlocked(player, data, id);
            if (!unlocked && !quest.rules().earlyProgress()) {
                return;
            }
            QuestProgress after = before;
            Map<String, Integer> counts = new HashMap<>(before.counts());
            for (Map.Entry<String, Objective> entry : quest.objectives().entrySet()) {
                String name = entry.getKey();
                TrackedObjective objective = (TrackedObjective) entry.getValue();
                if (!unlocked && !objective.countsWhileLocked()) {
                    continue;
                }
                OptionalInt start = before.starts().containsKey(name) ? OptionalInt.empty() : objective.start(player);
                if (start.isPresent()) {
                    after = after.start(name, start.getAsInt());
                }
                if (before.count(name) < objective.count()) {
                    counts.put(name, objective.measure(player, after.starts().getOrDefault(name, 0), before.count(name)));
                }
            }
            counts.values().removeIf(count -> count == 0);
            after = after.count(counts);
            if (!after.equals(before)) {
                data.put(player.getUUID(), id, after);
            }
        });
    }

    private static void finishQuests(ServerPlayer player) {
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        forEachQuest(player, (id, quest, sharers) -> {
            if (!data.get(player.getUUID(), id).complete() && isUnlocked(player, data, id)) {
                new Teamwork(data).finishIfDone(sharers, id, quest, now(player));
            }
        });
    }

    private static Set<UUID> sharers(ServerPlayer player, String id) {
        Book book = BookFiles.loaded().library().bookOf(id);
        return book != null && ServerConfig.sharesProgress(book)
                ? Teams.of(player.level().getServer(), player.getUUID()).map(Teams.Team::members).orElse(Set.of(player.getUUID()))
                : Set.of(player.getUUID());
    }

    private static TrackedObjective unfinished(ServerPlayer player, ClickPayload line) {
        Quest quest = BookFiles.loaded().library().quest(line.quest());
        if (quest == null || !(quest.objectives().get(line.objective()) instanceof TrackedObjective objective) || !JournalItem.isCarriedBy(player)) {
            return null;
        }
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        return !data.get(player.getUUID(), line.quest()).complete() && isUnlocked(player, data, line.quest()) && soFar(player, line) < objective.count() ? objective : null;
    }

    private static int soFar(ServerPlayer player, ClickPayload line) {
        return new Teamwork(QuestSavedData.of(player.level().getServer()))
                .seenBy(player.getUUID(), sharers(player, line.quest()), line.quest(), BookFiles.loaded().library().quest(line.quest())).count(line.objective());
    }

    public static void click(ServerPlayer player, ClickPayload line) {
        TrackedObjective objective = unfinished(player, line);
        if (objective == null) {
            return;
        }
        if (objective.drainsBlocks()) {
            CHOSEN.put(player.getUUID(), line);
        }
        int soFar = soFar(player, line);
        int handedIn = objective.click(player, soFar) - soFar;
        if (handedIn == 0) {
            Services.NETWORK.toPlayer(player, new NothingPayload(line.quest(), line.objective()));
        } else {
            handIn(player, line, handedIn);
        }
    }

    public static void touch(ServerPlayer player, Touch block) {
        ClickPayload line = CHOSEN.get(player.getUUID());
        TrackedObjective objective = line == null ? null : unfinished(player, line);
        if (objective == null) {
            player.sendOverlayMessage(Component.translatable("marginalia.touch.choose"));
            return;
        }
        int soFar = soFar(player, line);
        int after = objective.drain(block, soFar);
        if (after == soFar) {
            player.sendOverlayMessage(Component.translatable("marginalia.touch.nothing", GivenReward.text(BookFiles.loaded().library().quest(line.quest()).title())));
        } else {
            player.sendOverlayMessage(Component.translatable("marginalia.touch.handed_in", objective.amount(after)));
            handIn(player, line, after - soFar);
        }
    }

    private static void handIn(ServerPlayer player, ClickPayload line, int amount) {
        Quest quest = BookFiles.loaded().library().quest(line.quest());
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        QuestProgress before = data.get(player.getUUID(), line.quest());
        Map<String, Integer> counts = new HashMap<>(before.counts());
        counts.merge(line.objective(), amount, Integer::sum);
        data.put(player.getUUID(), line.quest(), before.count(counts));
        Set<UUID> sharers = sharers(player, line.quest());
        online(player.level().getServer(), sharers).forEach(QuestEvents::measure);
        new Teamwork(data).finishIfDone(sharers, line.quest(), quest, now(player));
        refresh(player.level().getServer(), sharers);
    }

    public static void claim(ServerPlayer player, ClaimPayload payload) {
        Quest quest = BookFiles.loaded().library().quest(payload.quest());
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        QuestProgress before = data.get(player.getUUID(), payload.quest());
        if (quest == null || !before.canClaim(quest) || !JournalItem.isCarriedBy(player)) {
            return;
        }
        Map<String, String> picks = new HashMap<>(payload.picks());
        picks.putAll(before.picks());
        picks.keySet().retainAll(quest.rewards().keySet());
        if (!quest.rewards().entrySet().stream().allMatch(reward -> before.claimed().contains(reward.getKey()) || ((GivenReward) reward.getValue()).accepts(picks.getOrDefault(reward.getKey(), "")))) {
            return;
        }
        Book book = BookFiles.loaded().library().bookOf(payload.quest());
        new Teamwork(data).claim(player.getUUID(), payload.quest(), quest, picks, book != null && ServerConfig.sharesRewards(book));
        for (Map.Entry<String, Reward> reward : quest.rewards().entrySet()) {
            if (!before.claimed().contains(reward.getKey())) {
                ((GivenReward) reward.getValue()).give(player, picks.getOrDefault(reward.getKey(), ""));
            }
        }
        refresh(player);
        refresh(player.level().getServer(), before.together());
    }

    public static void repeat(ServerPlayer player, RepeatPayload payload) {
        Quest quest = BookFiles.loaded().library().quest(payload.quest());
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        QuestProgress before = data.get(player.getUUID(), payload.quest());
        if (quest != null && before.isRepeatable(quest) && before.repeatableIn(quest, now(player)) == 0 && JournalItem.isCarriedBy(player)) {
            data.put(player.getUUID(), payload.quest(), before.again());
            refresh(player.level().getServer(), sharers(player, payload.quest()));
        }
    }

    private static long now(ServerPlayer player) {
        return player.level().getServer().overworld().getGameTime() / SharedConstants.TICKS_PER_SECOND;
    }

    public static void finish(ServerPlayer player, String id) {
        QuestSavedData data = QuestSavedData.of(player.level().getServer());
        data.put(player.getUUID(), id, data.get(player.getUUID(), id).finish(BookFiles.loaded().library().quest(id), Set.of(), now(player)));
        refresh(player);
    }

    public static void forget(ServerPlayer player, String id) {
        QuestSavedData.of(player.level().getServer()).forget(player.getUUID(), id);
        refresh(player);
    }

    private static Map<String, QuestProgress> seen(ServerPlayer player) {
        Teamwork teamwork = new Teamwork(QuestSavedData.of(player.level().getServer()));
        Map<String, QuestProgress> seen = new HashMap<>();
        forEachQuest(player, (id, quest, sharers) -> {
            QuestProgress progress = teamwork.seenBy(player.getUUID(), sharers, id, quest);
            seen.put(id, new QuestProgress(progress.counts(), Map.of(), progress.complete(), progress.claimed(), progress.picks(), Set.of(), progress.times(), progress.finishedAt()));
        });
        seen.values().removeIf(QuestProgress.EMPTY::equals);
        return seen;
    }

    private static Stream<ServerPlayer> online(MinecraftServer server, Set<UUID> players) {
        return players.stream().map(server.getPlayerList()::getPlayer).filter(Objects::nonNull);
    }

    private static void refresh(MinecraftServer server, Set<UUID> players) {
        online(server, players).forEach(QuestEvents::refresh);
    }

    private static void refresh(ServerPlayer player) {
        Map<String, QuestProgress> now = seen(player);
        Map<String, QuestProgress> before = SHOWN.put(player.getUUID(), now);
        Map<String, QuestProgress> changes = new HashMap<>(now);
        if (before != null) {
            before.keySet().forEach(id -> changes.putIfAbsent(id, QuestProgress.EMPTY));
            changes.entrySet().removeIf(entry -> entry.getValue().equals(before.getOrDefault(entry.getKey(), QuestProgress.EMPTY)));
        }
        if (!changes.isEmpty()) {
            Services.NETWORK.toPlayer(player, new ProgressPayload(changes, false));
        }
    }
}
