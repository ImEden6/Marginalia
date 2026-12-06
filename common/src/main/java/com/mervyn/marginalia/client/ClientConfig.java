package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.core.PageTurner;
import com.mervyn.marginalia.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class ClientConfig {

    private static final String TURN_MILLIS = "turn_millis";
    private static final int LONGEST_TURN = 2000;
    private static final String REDUCED_MOTION = "reduced_motion";
    private static final Path FILE = Services.PLATFORM.getConfigDir().resolve("marginalia-client.properties");

    private static int turnMillis = PageTurner.USUAL_MILLIS;
    private static boolean reducedMotion;

    public static int turnMillis() {
        return reducedMotion ? 0 : turnMillis;
    }

    public static boolean reducedMotion() {
        return reducedMotion;
    }

    public static void load() {
        Properties properties = new Properties();
        try {
            if (Files.exists(FILE)) {
                try (Reader reader = Files.newBufferedReader(FILE)) {
                    properties.load(reader);
                }
                turnMillis = Math.clamp(Integer.parseInt(properties.getProperty(TURN_MILLIS, String.valueOf(turnMillis)).trim()), 0, LONGEST_TURN);
                reducedMotion = Boolean.parseBoolean(properties.getProperty(REDUCED_MOTION, "false").trim());
            } else {
                properties.setProperty(TURN_MILLIS, String.valueOf(turnMillis));
                properties.setProperty(REDUCED_MOTION, String.valueOf(reducedMotion));
                Files.createDirectories(FILE.getParent());
                try (Writer writer = Files.newBufferedWriter(FILE)) {
                    properties.store(writer, "turn_millis is how long a page takes to turn, from 0 to " + LONGEST_TURN + ". 0 turns pages instantly. The cover takes twice as long as a page. reduced_motion=true stops every animation in the book.");
                }
            }
        } catch (IOException | NumberFormatException e) {
            Constants.LOG.error("Could not read {}: {}", FILE, e.getMessage());
        }
    }
}
