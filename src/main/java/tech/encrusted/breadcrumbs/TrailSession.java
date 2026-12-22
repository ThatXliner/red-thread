package tech.encrusted.breadcrumbs;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tech.encrusted.breadcrumbs.trail.Trail;
import tech.encrusted.breadcrumbs.trail.TrailFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The trail for one world (server or singleplayer save) and dimension, plus whether recording is
 * on there. Both live on disk under {@code breadcrumbs/<world>/}, so a disconnect, crash or
 * restart picks up exactly where it stopped.
 */
final class TrailSession {
    private static final Logger LOG = LoggerFactory.getLogger("breadcrumbs");

    final String world;
    final String dimension;
    final Trail trail;
    private final TrailFile file;
    private final Path recordingMarker;
    private boolean recording;
    private boolean dirty;

    private TrailSession(String world, String dimension, Trail trail, TrailFile file, Path recordingMarker) {
        this.world = world;
        this.dimension = dimension;
        this.trail = trail;
        this.file = file;
        this.recordingMarker = recordingMarker;
        this.recording = Files.exists(recordingMarker);
    }

    static TrailSession open(Path root, String world, String dimension) {
        Path dir = root.resolve(world);
        TrailFile file = new TrailFile(dir.resolve(dimension + ".bct"));
        Trail trail;
        try {
            trail = file.load();
        } catch (IOException e) {
            LOG.error("Could not load trail {}, starting an empty one", file.path(), e);
            trail = new Trail();
        }
        // Whatever happened since the last session (travel, teleport) is not part of the walk.
        trail.startSegment();
        return new TrailSession(world, dimension, trail, file, dir.resolve("recording"));
    }

    boolean matches(String world, String dimension) {
        return this.world.equals(world) && this.dimension.equals(dimension);
    }

    boolean recording() {
        return recording;
    }

    void setRecording(boolean on) {
        if (on == recording) {
            return;
        }
        recording = on;
        if (on) {
            trail.startSegment();
        }
        try {
            if (on) {
                Files.createDirectories(recordingMarker.getParent());
                Files.writeString(recordingMarker, "");
            } else {
                Files.deleteIfExists(recordingMarker);
            }
        } catch (IOException e) {
            LOG.warn("Could not persist recording state: {}", e.toString());
        }
    }

    void markDirty() {
        dirty = true;
    }

    void clear() {
        trail.clear();
        dirty = true;
        save();
    }

    void save() {
        if (!dirty) {
            return;
        }
        try {
            file.save(trail);
            dirty = false;
        } catch (IOException e) {
            LOG.error("Could not save trail {}", file.path(), e);
        }
    }
}
