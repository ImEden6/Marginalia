package com.mervyn.marginalia.team;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.Book;
import com.mervyn.marginalia.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

public class ServerConfig {

    private enum Sharing {
        BOOK, TEAM, PLAYER;

        static final List<String> KEYS = Arrays.stream(values()).map(Sharing::key).toList();

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        boolean shares(boolean bookShares) {
            return this == BOOK ? bookShares : this == TEAM;
        }
    }

    private static final Path FILE = Services.PLATFORM.getConfigDir().resolve("marginalia-server.properties");
    private static final String HELP = """
            teams picks the team mod: auto, ftbteams, openpartiesandclaims or none. auto prefers FTB Teams.
            progress and rewards say who shares them: team, player, or book to let each book decide.
            editor says where operators can open the book editor, which writes into the world's datapacks: singleplayer, always or never.""";

    private static String teams = "auto";
    private static String editor = "singleplayer";
    private static Sharing progress = Sharing.BOOK;
    private static Sharing rewards = Sharing.BOOK;

    static String teams() {
        return teams;
    }

    public static boolean allowsEditing(boolean dedicated) {
        return editor.equals("always") || editor.equals("singleplayer") && !dedicated;
    }

    public static boolean sharesProgress(Book book) {
        return progress.shares(book.teamProgress());
    }

    public static boolean sharesRewards(Book book) {
        return rewards.shares(book.teamRewards());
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
                properties.setProperty("editor", editor);
                properties.setProperty("progress", progress.key());
                properties.setProperty("rewards", rewards.key());
                Files.createDirectories(FILE.getParent());
                try (Writer writer = Files.newBufferedWriter(FILE)) {
                    properties.store(writer, HELP);
                }
            }
        } catch (IOException e) {
            Constants.LOG.error("Could not read {}: {}", FILE, e.getMessage());
        }
        teams = read(properties, "teams", "auto", List.of("auto", "ftbteams", "openpartiesandclaims", "none"));
        editor = read(properties, "editor", "singleplayer", List.of("singleplayer", "always", "never"));
        progress = Sharing.valueOf(read(properties, "progress", Sharing.BOOK.key(), Sharing.KEYS).toUpperCase(Locale.ROOT));
        rewards = Sharing.valueOf(read(properties, "rewards", Sharing.BOOK.key(), Sharing.KEYS).toUpperCase(Locale.ROOT));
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
