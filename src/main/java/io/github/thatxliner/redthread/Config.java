package io.github.thatxliner.redthread;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** {@code config/redthread.json}. Missing or broken files fall back to the defaults below. */
public final class Config {
    private static final Logger LOG = LoggerFactory.getLogger("redthread");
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

    public static final double MIN_POINT_SPACING = 0.1;
    public static final double MAX_POINT_SPACING = 16;
    public static final double MIN_RENDER_DISTANCE = 4;
    public static final double MAX_RENDER_DISTANCE = 1024;
    public static final int MAX_ARROW_EVERY = 200;
    public static final float MIN_LINE_WIDTH = 0.5f;
    public static final float MAX_LINE_WIDTH = 20f;

    private transient Path path;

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
        config.path = path;
        config.save();
        return config;
    }

    /** Clamps every value into range and writes the file. Changes apply live, because the mod reads this object every frame. */
    public void save() {
        pointSpacing = Math.clamp(pointSpacing, MIN_POINT_SPACING, MAX_POINT_SPACING);
        renderDistance = Math.clamp(renderDistance, MIN_RENDER_DISTANCE, MAX_RENDER_DISTANCE);
        arrowEvery = Math.clamp(arrowEvery, 1, MAX_ARROW_EVERY);
        lineWidth = Math.clamp(lineWidth, MIN_LINE_WIDTH, MAX_LINE_WIDTH);
        if (arrowColor == null) {
            arrowColor = new Config().arrowColor;
        }
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(path, GSON.toJson(this));
        } catch (IOException e) {
            LOG.warn("Could not write {}: {}", path, e.toString());
        }
    }

    public static int argb(String hex, int fallback) {
        try {
            String h = hex.startsWith("#") ? hex.substring(1) : hex;
            long v = Long.parseLong(h, 16);
            return h.length() <= 6 ? (int) (0xFF000000L | v) : (int) v;
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}
