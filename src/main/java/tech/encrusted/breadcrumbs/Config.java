package tech.encrusted.breadcrumbs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** {@code config/breadcrumbs.json}. Missing or broken files fall back to the defaults below. */
public final class Config {
    private static final Logger LOG = LoggerFactory.getLogger("breadcrumbs");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Blocks walked between recorded points. */
    public double pointSpacing = 0.5;
    /** Only trail within this many blocks of the camera is drawn. */
    public double renderDistance = 48;
    public boolean renderThroughWalls = true;
    /** Draw an arrow pointing back toward where recording started every this many points. */
    public int arrowEvery = 12;
    public String arrowColor = "#FFD000";
    /** Show each trail's name above its first point. */
    public boolean showLabels = true;
    public float lineWidth = 3f;

    public static Config load(Path path) {
        Config config = new Config();
        if (Files.exists(path)) {
            try {
                Config read = GSON.fromJson(Files.readString(path), Config.class);
                if (read != null) {
                    config = read;
                }
            } catch (IOException | JsonParseException e) {
                LOG.warn("Ignoring unreadable {}: {}", path, e.toString());
            }
        }
        config.pointSpacing = Math.max(0.1, config.pointSpacing);
        config.renderDistance = Math.max(4, config.renderDistance);
        config.arrowEvery = Math.max(1, config.arrowEvery);
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(config));
        } catch (IOException e) {
            LOG.warn("Could not write {}: {}", path, e.toString());
        }
        return config;
    }

    static int argb(String hex, int fallback) {
        try {
            String h = hex.startsWith("#") ? hex.substring(1) : hex;
            long v = Long.parseLong(h, 16);
            return h.length() <= 6 ? (int) (0xFF000000L | v) : (int) v;
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
