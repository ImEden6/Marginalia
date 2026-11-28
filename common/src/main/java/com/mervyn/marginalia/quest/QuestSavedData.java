package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.QuestProgress;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class QuestSavedData extends SavedData {

    private static final Codec<QuestProgress> PROGRESS = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("counts", Map.of()).forGetter(QuestProgress::counts),
            Codec.BOOL.optionalFieldOf("complete", false).forGetter(QuestProgress::complete),
            Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("claimed", Set.of()).forGetter(QuestProgress::claimed)
    ).apply(instance, QuestProgress::new));

    private static final Codec<QuestSavedData> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.unboundedMap(Codec.STRING, PROGRESS))
            .xmap(QuestSavedData::new, data -> data.players)
            .fieldOf("players").codec();

    // The command storage fixer never rewrites its contents, and Fabric's vanilla class does not accept null here.
    private static final SavedDataType<QuestSavedData> TYPE = new SavedDataType<>(
            Constants.id("progress"), () -> new QuestSavedData(Map.of()), CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    private final Map<UUID, Map<String, QuestProgress>> players = new HashMap<>();

    private QuestSavedData(Map<UUID, Map<String, QuestProgress>> players) {
        players.forEach((player, quests) -> this.players.put(player, new HashMap<>(quests)));
    }

    public static QuestSavedData of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public Map<String, QuestProgress> all(UUID player) {
        return players.getOrDefault(player, Map.of());
    }

    public QuestProgress get(UUID player, String quest) {
        return all(player).getOrDefault(quest, QuestProgress.EMPTY);
    }

    public void put(UUID player, String quest, QuestProgress progress) {
        players.computeIfAbsent(player, id -> new HashMap<>()).put(quest, progress);
        setDirty();
    }
}
