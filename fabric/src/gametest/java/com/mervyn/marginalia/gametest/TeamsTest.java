package com.mervyn.marginalia.gametest;

import com.mervyn.marginalia.client.ClientLibrary;
import com.mervyn.marginalia.core.QuestProgress;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.network.ClaimPayload;
import com.mervyn.marginalia.quest.QuestEvents;
import com.mervyn.marginalia.quest.QuestSavedData;
import com.mervyn.marginalia.team.ServerConfig;
import com.mervyn.marginalia.team.Teams;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import xaero.pac.common.parties.party.member.PartyMemberRank;
import xaero.pac.common.server.api.OpenPACServerAPI;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;

import static com.mervyn.marginalia.gametest.BookScreenTest.check;

public class TeamsTest implements FabricClientGameTest {

    private static final String LOGS = "fieldnotes:journal/first_steps#gather_logs";
    private static final String NIGHT = "fieldnotes:journal/first_steps#first_night";
    private static final UUID FRIEND = new UUID(4, 2);

    @Override
    public void runTest(ClientGameTestContext context) {
        boolean ftb = FabricLoader.getInstance().isModLoaded("ftbteams");
        if (!ftb && !FabricLoader.getInstance().isModLoaded("openpartiesandclaims")) {
            return;
        }
        try (TestSingleplayerContext game = context.worldBuilder().create()) {
            game.getServer().runCommand("gamemode survival @a");
            context.waitTicks(30);
            check("nobody starts in a team", game.getServer().computeOnServer(server -> Teams.of(server, player(server).getUUID()).isEmpty()));
            game.getServer().runOnServer(server -> {
                if (ftb) {
                    server.getCommands().performPrefixedCommand(player(server).createCommandSourceStack(), "ftbteams party create Crew");
                } else {
                    OpenPACServerAPI.get(server).getPartyManager().createPartyForOwner(player(server)).addMember(FRIEND, PartyMemberRank.MEMBER, "Friend");
                    QuestSavedData.of(server).put(FRIEND, LOGS, QuestProgress.EMPTY.count(Map.of("logs", 5)));
                }
            });
            context.waitTicks(30);
            check("the team mod is asked", game.getServer().computeOnServer(server ->
                    Teams.of(server, player(server).getUUID()).orElseThrow().members().contains(player(server).getUUID())));
            game.getServer().runCommand("give @a minecraft:oak_log " + (ftb ? 8 : 3));
            context.waitFor(minecraft -> ClientLibrary.progress(LOGS).complete());
            if (!ftb) {
                check("the friend who is away gets it too", game.getServer().computeOnServer(server -> QuestSavedData.of(server).get(FRIEND, LOGS).complete()));
                checkConfig(context, game);
            }
        }
    }

    private static void checkConfig(ClientGameTestContext context, TestSingleplayerContext game) {
        configure("teams=auto\nprogress=player\nrewards=team\n");
        game.getServer().runOnServer(server -> QuestSavedData.of(server).put(FRIEND, NIGHT, QuestProgress.EMPTY.count(Map.of("torches", 16, "bed", 1))));
        game.getServer().runCommand("give @a minecraft:torch 2");
        context.waitFor(minecraft -> ClientLibrary.progress(NIGHT).count("torches") == 2);
        context.waitTicks(30);
        check("the server can turn sharing off", !context.computeOnClient(minecraft -> ClientLibrary.progress(NIGHT).complete()));
        game.getServer().runOnServer(server -> QuestEvents.claim(player(server), new ClaimPayload(LOGS, Map.of())));
        check("and give one reward per team", game.getServer().computeOnServer(server ->
                !QuestSavedData.of(server).get(FRIEND, LOGS).canClaim(BookFiles.loaded().library().quest(LOGS))));
        configure("teams=auto\nprogress=everyone\nrewards=book\n");
        context.waitFor(minecraft -> ClientLibrary.progress(NIGHT).complete());
        configure("teams=auto\nprogress=book\nrewards=book\n");
    }

    private static void configure(String settings) {
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("marginalia-server.properties"), settings);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ServerConfig.load();
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }
}
