package dev.stunslam;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

final class Config {
    static int x = 2, y = 40;          // Position in Prozent des Bildschirms
    static int pearl = 3;              // 0 aus, 1 Punkt, 2 Feedback, 3 beides
    static int color = 0x55CCFF;       // hellblau
    static boolean ms = true, enabled = true, stun = true, spear = true, dtap = true;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("stunslam.properties");
    }

    static void load() {
        if (!Files.exists(file())) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            p.load(r);
            x = Integer.parseInt(p.getProperty("x", "2"));
            y = Integer.parseInt(p.getProperty("y", "40"));
            color = Integer.parseInt(p.getProperty("color", "55CCFF"), 16);
            ms = Boolean.parseBoolean(p.getProperty("ms", "true"));
            stun = Boolean.parseBoolean(p.getProperty("stun", "true"));
            spear = Boolean.parseBoolean(p.getProperty("spear", "true"));
            pearl = Integer.parseInt(p.getProperty("pearl", "3"));
            dtap = Boolean.parseBoolean(p.getProperty("dtap", "true"));
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
        } catch (IOException | NumberFormatException e) {
            System.err.println("[stunslam] config: " + e);
        }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("x", "" + x);
        p.setProperty("y", "" + y);
        p.setProperty("color", Integer.toHexString(color));
        p.setProperty("ms", "" + ms);
        p.setProperty("stun", "" + stun);
        p.setProperty("spear", "" + spear);
        p.setProperty("pearl", "" + pearl);
        p.setProperty("dtap", "" + dtap);
        p.setProperty("enabled", "" + enabled);
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "Stun Slam Trainer");
        } catch (IOException e) {
            System.err.println("[stunslam] config: " + e);
        }
    }
}
