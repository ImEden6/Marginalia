package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class ClientConfig {

    private static final String TURN_MILLIS = "turn_millis";
    private static final Path FILE = Services.PLATFORM.getConfigDir().resolve("marginalia-client.properties");

    private static int turnMillis = 180;

    public static int turnMillis() {
        return turnMillis;
    }

    public static void load() {
        Properties properties = new Properties();
        try {
            if (Files.exists(FILE)) {
                try (Reader reader = Files.newBufferedReader(FILE)) {
                    properties.load(reader);
                }
                turnMillis = Math.clamp(Integer.parseInt(properties.getProperty(TURN_MILLIS, "180").trim()), 0, 2000);
            } else {
                properties.setProperty(TURN_MILLIS, String.valueOf(turnMillis));
                Files.createDirectories(FILE.getParent());
                try (Writer writer = Files.newBufferedWriter(FILE)) {
                    properties.store(writer, "How long a page takes to turn. 0 turns pages instantly.");
                }
            }
        } catch (IOException | NumberFormatException e) {
            Constants.LOG.error("Could not read {}: {}", FILE, e.getMessage());
        }
    }
}
