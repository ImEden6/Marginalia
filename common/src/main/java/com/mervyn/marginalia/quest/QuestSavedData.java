package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Annotations;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.core.Teamwork;
import com.mervyn.marginalia.data.AnnotationCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

public class QuestSavedData extends SavedData implements Teamwork.Records {

    private static final Codec<QuestProgress> PROGRESS = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("counts", Map.of()).forGetter(QuestProgress::counts),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("starts", Map.of()).forGetter(QuestProgress::starts),
            Codec.BOOL.optionalFieldOf("complete", false).forGetter(QuestProgress::complete),
            Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("claimed", Set.of()).forGetter(QuestProgress::claimed),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("picks", Map.of()).forGetter(QuestProgress::picks),
            UUIDUtil.STRING_CODEC.listOf().<Set<UUID>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("together", Set.of()).forGetter(QuestProgress::together),
            Codec.INT.optionalFieldOf("times", 0).forGetter(QuestProgress::times),
            Codec.LONG.optionalFieldOf("finished_at", 0L).forGetter(QuestProgress::finishedAt)
    ).apply(instance, QuestProgress::new));

    private static final Codec<QuestSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, PROGRESS)).fieldOf("players").forGetter(data -> data.players),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.STRING.listOf()).optionalFieldOf("given", Map.of()).forGetter(data -> data.given),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, AnnotationCodecs.ANNOTATIONS)).optionalFieldOf("annotations", Map.of()).forGetter(data -> data.annotations),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.CODEC.listOf()).optionalFieldOf("kept", Map.of()).forGetter(data -> data.kept),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.STRING_CODEC).optionalFieldOf("teams", Map.of()).forGetter(data -> data.teams)
    ).apply(instance, QuestSavedData::new));

    // The command storage fixer never rewrites its contents, and Fabric's vanilla class does not accept null here.
    private static final SavedDataType<QuestSavedData> TYPE = new SavedDataType<>(
            Constants.id("progress"), () -> new QuestSavedData(Map.of(), Map.of(), Map.of(), Map.of(), Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<UUID, Map<String, QuestProgress>> players = new HashMap<>();
    private final Map<UUID, List<String>> given;
    private final Map<UUID, Map<String, Annotations>> annotations = new HashMap<>();
    private final Map<UUID, List<ItemStack>> kept;
    private final Map<UUID, UUID> teams;

    private QuestSavedData(Map<UUID, Map<String, QuestProgress>> players, Map<UUID, List<String>> given,
                           Map<UUID, Map<String, Annotations>> annotations, Map<UUID, List<ItemStack>> kept, Map<UUID, UUID> teams) {
        players.forEach((player, quests) -> this.players.put(player, new HashMap<>(quests)));
        this.given = new HashMap<>(given);
        annotations.forEach((player, books) -> this.annotations.put(player, new HashMap<>(books)));
        this.kept = new HashMap<>(kept);
        this.teams = new HashMap<>(teams);
    }

    public static QuestSavedData of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    @Override
    public QuestProgress get(UUID player, String quest) {
        return players.getOrDefault(player, Map.of()).getOrDefault(quest, QuestProgress.EMPTY);
    }

    @Override
    public void put(UUID player, String quest, QuestProgress progress) {
        players.computeIfAbsent(player, id -> new HashMap<>()).put(quest, progress);
        setDirty();
    }

    public void forget(UUID player, String quest) {
        players.getOrDefault(player, new HashMap<>()).remove(quest);
        setDirty();
    }

    public UUID team(UUID player) {
        return teams.get(player);
    }

    public void setTeam(UUID player, UUID team) {
        if (team == null) {
            teams.remove(player);
        } else {
            teams.put(player, team);
        }
        setDirty();
    }

    public Annotations annotations(UUID player, String book) {
        return annotations.getOrDefault(player, Map.of()).getOrDefault(book, Annotations.EMPTY);
    }

    public void remember(UUID player, String book, Annotations written) {
        annotations.computeIfAbsent(player, id -> new HashMap<>()).put(book, written);
        setDirty();
    }

    public void keep(UUID player, List<ItemStack> stacks) {
        kept.merge(player, stacks, (before, more) -> Stream.concat(before.stream(), more.stream()).toList());
        setDirty();
    }

    public List<ItemStack> takeKept(UUID player) {
        List<ItemStack> stacks = kept.remove(player);
        if (stacks == null) {
            return List.of();
        }
        setDirty();
        return stacks;
    }

    public boolean isFirstTime(UUID player, String book) {
        List<String> before = given.getOrDefault(player, List.of());
        if (before.contains(book)) {
            return false;
        }
        given.put(player, Stream.concat(before.stream(), Stream.of(book)).toList());
        setDirty();
        return true;
    }
}
