package com.mervyn.marginalia.team;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import net.minecraft.server.MinecraftServer;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

class FtbTeams implements Teams.Provider {

    @Override
    public Optional<Teams.Team> teamOf(MinecraftServer server, UUID player) {
        if (!FTBTeamsAPI.api().isManagerLoaded()) {
            return Optional.empty();
        }
        return FTBTeamsAPI.api().getManager().getTeamForPlayerID(player)
                .filter(Team::isPartyTeam)
                .map(team -> new Teams.Team(team.getId(), Set.copyOf(team.getMembers())));
    }
}
