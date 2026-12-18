package pl.bartek;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Ustawienia modyfikacji zapisywane w config/bartekfx.properties. */
public final class Config {
    private Config() {}

    public static Theme theme = Theme.TURKUS;
    public static int tracerColor = 0xFFD740;
    public static boolean tracerFollowTheme = false;
    public static boolean nameTag = true;
    public static boolean box = true;
    public static boolean distance = true;
    public static boolean rounded = true;
    public static float opacity = 0.88f;
    public static boolean healthBar = true;
    public static boolean smoothAnim = true;
    public static boolean smoothScale = true;
    public static float panelScale = 1.0f;
    public static boolean customPanel = false;
    public static int customColor = 0x22F0B0;
    public static boolean sounds = true;
    public static float volume = 0.6f;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("bartekfx.properties");
    }

    public static int accent() { return customPanel ? customColor : theme.accent; }

    /** Kolor bazowy tla panelu (motyw albo przyciemniona wersja wlasnego koloru). */
    public static int base() {
        return customPanel ? Draw0.mix(0x0B0F14, customColor, 0.2f) : theme.base;
    }

    public static int tracerRgb() { return tracerFollowTheme ? accent() : tracerColor; }

    public static void load() {
        try {
            Path p = file();
            if (!Files.exists(p)) return;
            Properties pr = new Properties();
            try (InputStream in = Files.newInputStream(p)) { pr.load(in); }
            try { theme = Theme.valueOf(pr.getProperty("theme", "TURKUS")); } catch (Exception ignored) { }
            tracerColor = Integer.parseInt(pr.getProperty("tracerColor", "FFD740"), 16) & 0xFFFFFF;
            tracerFollowTheme = Boolean.parseBoolean(pr.getProperty("tracerFollowTheme", "false"));
            nameTag = Boolean.parseBoolean(pr.getProperty("nameTag", "true"));
            box = Boolean.parseBoolean(pr.getProperty("box", "true"));
            distance = Boolean.parseBoolean(pr.getProperty("distance", "true"));
            rounded = Boolean.parseBoolean(pr.getProperty("rounded", "true"));
            opacity = Math.max(0.3f, Math.min(1f, Float.parseFloat(pr.getProperty("opacity", "0.88"))));
            healthBar = Boolean.parseBoolean(pr.getProperty("healthBar", "true"));
            smoothAnim = Boolean.parseBoolean(pr.getProperty("smoothAnim", "true"));
            smoothScale = Boolean.parseBoolean(pr.getProperty("smoothScale", "true"));
            panelScale = Math.max(0.6f, Math.min(1.5f, Float.parseFloat(pr.getProperty("panelScale", "1.0"))));
            customPanel = Boolean.parseBoolean(pr.getProperty("customPanel", "false"));
            customColor = Integer.parseInt(pr.getProperty("customColor", "22F0B0"), 16) & 0xFFFFFF;
            sounds = Boolean.parseBoolean(pr.getProperty("sounds", "true"));
            volume = Math.max(0f, Math.min(1f, Float.parseFloat(pr.getProperty("volume", "0.6"))));
        } catch (Exception ignored) {
            // uszkodzony plik - zostaja domyslne
        }
    }

    public static void save() {
        try {
            Properties pr = new Properties();
            pr.setProperty("theme", theme.name());
            pr.setProperty("tracerColor", String.format("%06X", tracerColor));
            pr.setProperty("tracerFollowTheme", Boolean.toString(tracerFollowTheme));
            pr.setProperty("nameTag", Boolean.toString(nameTag));
            pr.setProperty("box", Boolean.toString(box));
            pr.setProperty("distance", Boolean.toString(distance));
            pr.setProperty("rounded", Boolean.toString(rounded));
            pr.setProperty("opacity", Float.toString(opacity));
            pr.setProperty("healthBar", Boolean.toString(healthBar));
            pr.setProperty("smoothAnim", Boolean.toString(smoothAnim));
            pr.setProperty("smoothScale", Boolean.toString(smoothScale));
            pr.setProperty("panelScale", Float.toString(panelScale));
            pr.setProperty("customPanel", Boolean.toString(customPanel));
            pr.setProperty("customColor", String.format("%06X", customColor));
            pr.setProperty("sounds", Boolean.toString(sounds));
            pr.setProperty("volume", Float.toString(volume));
            try (OutputStream out = Files.newOutputStream(file())) { pr.store(out, "BartekFX / BombaMod"); }
        } catch (Exception ignored) {
        }
    }

    private static final class Draw0 {
        static int mix(int a, int b, float t) {
            int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
            int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
            int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
            return (r << 16) | (g << 8) | bl;
        }
    }
}
