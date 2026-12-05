package com.mervyn.marginalia.team;

import com.mervyn.marginalia.platform.Services;
import net.minecraft.server.MinecraftServer;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class Teams {

    public record Team(UUID id, Set<UUID> members) {
    }

    interface Provider {

        Optional<Team> teamOf(MinecraftServer server, UUID player);
    }

    private static final String FTB = "ftbteams";
    private static final String OPAC = "openpartiesandclaims";

    private static Provider provider = (server, player) -> Optional.empty();

    public static void find() {
        if (isWanted(FTB)) {
            provider = new FtbTeams();
        } else if (isWanted(OPAC)) {
            provider = new OpacTeams();
        }
    }

    private static boolean isWanted(String mod) {
        String wanted = ServerConfig.teams();
        return Services.PLATFORM.isModLoaded(mod) && (wanted.equals("auto") || wanted.equals(mod));
    }

    public static Optional<Team> of(MinecraftServer server, UUID player) {
        return provider.teamOf(server, player);
    }
}
