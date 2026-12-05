package com.mervyn.marginalia.team;

import net.minecraft.server.MinecraftServer;
import xaero.pac.common.parties.party.member.api.IPartyMemberAPI;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.parties.party.api.IServerPartyAPI;

import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

class OpacTeams implements Teams.Provider {

    @Override
    public Optional<Teams.Team> teamOf(MinecraftServer server, UUID player) {
        IServerPartyAPI party = OpenPACServerAPI.get(server).getPartyManager().getPartyByMember(player);
        return Optional.ofNullable(party)
                .map(found -> new Teams.Team(found.getId(), found.getMemberInfoStream().map(IPartyMemberAPI::getUUID).collect(Collectors.toUnmodifiableSet())));
    }
}
