package com.mervyn.marginalia.team;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

public class ServerConfig {

    private static final Path FILE = Services.PLATFORM.getConfigDir().resolve("marginalia-server.properties");
    private static final String HELP = """
            teams picks the team mod: auto, ftbteams, openpartiesandclaims or none. auto prefers FTB Teams.
            progress and rewards say who shares them: team, player, or book to let each book decide.""";

    private static String teams = "auto";
    private static String progress = "book";
    private static String rewards = "book";

    static String teams() {
        return teams;
    }

    public static boolean sharesProgress(Book book) {
        return progress.equals("book") ? book.teamProgress() : progress.equals("team");
    }

    public static boolean sharesRewards(Book book) {
        return rewards.equals("book") ? book.teamRewards() : rewards.equals("team");
    }

    public static void load() {
        Properties properties = new Properties();
        try {
            if (Files.exists(FILE)) {
                try (Reader reader = Files.newBufferedReader(FILE)) {
                    properties.load(reader);
                }
            } else {
                properties.setProperty("teams", teams);
                properties.setProperty("progress", progress);
                properties.setProperty("rewards", rewards);
                Files.createDirectories(FILE.getParent());
                try (Writer writer = Files.newBufferedWriter(FILE)) {
                    properties.store(writer, HELP);
                }
            }
        } catch (IOException e) {
            Constants.LOG.error("Could not read {}: {}", FILE, e.getMessage());
        }
        teams = read(properties, "teams", "auto", List.of("auto", "ftbteams", "openpartiesandclaims", "none"));
        progress = read(properties, "progress", "book", List.of("book", "team", "player"));
        rewards = read(properties, "rewards", "book", List.of("book", "team", "player"));
    }

    private static String read(Properties properties, String key, String usual, List<String> choices) {
        String value = properties.getProperty(key, usual).trim();
        if (choices.contains(value)) {
            return value;
        }
        Constants.LOG.error("{} in {} can't be {}, only {}. Using {}.", key, FILE, value, String.join(", ", choices), usual);
        return usual;
    }
}
