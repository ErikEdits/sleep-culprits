package com.erikedits.sleepculprits;

import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Settings in config/sleepculprits.properties. The file is written with the defaults
 * on first use and read again whenever it changes, so edits apply without a restart.
 */
public final class Config {
    private static final String FILE_NAME = "sleepculprits.properties";
    private static final int DEFAULT_COLOR = 0xFF4040;

    private static Config current;
    private static long loadedStamp = Long.MIN_VALUE;
    private static long lastCheck;

    /** How long the outline lasts at most, in seconds. */
    public int highlightSeconds = 30;
    /** Outline colour as RGB. */
    public int outlineColor = DEFAULT_COLOR;
    /** List the monsters with distance and direction in chat. */
    public boolean listInChat = true;
    /** Say so in chat once every monster near the bed is gone. */
    public boolean allClearMessage = true;
    /** Show a line under the crosshair while looking at a bed. */
    public boolean bedStatus = true;

    private Config() {
    }

    public static Config get() {
        long now = System.currentTimeMillis();
        if (current == null || now - lastCheck > 2000) {
            lastCheck = now;
            reloadIfChanged();
        }
        return current;
    }

    private static Path path() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve(FILE_NAME);
    }

    private static void reloadIfChanged() {
        Path path = path();
        try {
            if (!Files.exists(path)) {
                Config defaults = new Config();
                defaults.write(path);
                current = defaults;
                loadedStamp = Files.getLastModifiedTime(path).toMillis();
                return;
            }
            long stamp = Files.getLastModifiedTime(path).toMillis();
            if (current != null && stamp == loadedStamp) {
                return;
            }
            Properties properties = new Properties();
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
            Config config = new Config();
            config.highlightSeconds = clamp(parseInt(properties.getProperty("highlightSeconds"), config.highlightSeconds), 1, 600);
            config.outlineColor = parseColor(properties.getProperty("outlineColor"), config.outlineColor);
            config.listInChat = parseBoolean(properties.getProperty("listInChat"), config.listInChat);
            config.allClearMessage = parseBoolean(properties.getProperty("allClearMessage"), config.allClearMessage);
            config.bedStatus = parseBoolean(properties.getProperty("bedStatus"), config.bedStatus);
            current = config;
            loadedStamp = stamp;
        } catch (IOException | RuntimeException e) {
            if (current == null) {
                current = new Config();
            }
        }
    }

    private void write(Path path) throws IOException {
        Files.createDirectories(path.getParent());
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write("# Sleep Culprits settings. Changes apply within a few seconds, no restart needed.\n");
            writer.write("\n# How long the monsters stay outlined at most, in seconds (1-600).\n");
            writer.write("highlightSeconds=" + highlightSeconds + "\n");
            writer.write("\n# Outline colour as a hex RGB value, for example #FF4040 (red) or #FFD700 (gold).\n");
            writer.write(String.format("outlineColor=#%06X%n", outlineColor));
            writer.write("\n# List the monsters with distance and direction in chat (true/false).\n");
            writer.write("listInChat=" + listInChat + "\n");
            writer.write("\n# Tell you in chat when every monster near your bed is gone (true/false).\n");
            writer.write("allClearMessage=" + allClearMessage + "\n");
            writer.write("\n# Show under the crosshair whether a bed you look at is ready: monsters nearby,\n");
            writer.write("# time until night, or a warning where beds explode (true/false).\n");
            writer.write("bedStatus=" + bedStatus + "\n");
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int parseColor(String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        String hex = value.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        } else if (hex.startsWith("0x") || hex.startsWith("0X")) {
            hex = hex.substring(2);
        }
        try {
            return Integer.parseInt(hex, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static boolean parseBoolean(String value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        String v = value.trim();
        if (v.equalsIgnoreCase("true")) {
            return true;
        }
        if (v.equalsIgnoreCase("false")) {
            return false;
        }
        return fallback;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
