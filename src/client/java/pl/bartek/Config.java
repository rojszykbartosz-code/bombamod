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

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("bartekfx.properties");
    }

    public static int accent() { return theme.accent; }

    public static int tracerRgb() { return tracerFollowTheme ? theme.accent : tracerColor; }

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
            try (OutputStream out = Files.newOutputStream(file())) { pr.store(out, "BartekFX / BombaMod"); }
        } catch (Exception ignored) {
        }
    }
}
