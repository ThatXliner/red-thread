package io.github.thatxliner.redthread;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.github.thatxliner.redthread.trail.Trail;
import io.github.thatxliner.redthread.trail.TrailFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/**
 * The named trails for one world (server or singleplayer save) and dimension.
 *
 * <p>On disk: {@code redthread/<world>/<dimension>/<id>.bct} holds each trail's points,
 * {@code trails.json} next to them holds names, colors, visibility and which trail is recorded
 * into, and {@code redthread/<world>/recording} marks that recording is on in that world.
 * A disconnect, crash or restart picks up exactly where it stopped.
 */
final class TrailSession {
    private static final Logger LOG = LoggerFactory.getLogger("redthread");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final String[] PALETTE = {
            "#00E5FF", "#FF4FD8", "#7CFF4F", "#FF8C1A", "#B48CFF", "#FF4040", "#FFFFFF", "#3D7BFF"};

    static final class Entry {
        final String id;
        String name;
        String color;
        boolean visible;
        final Trail trail;
        private final TrailFile file;
        private boolean dirty;

        private Entry(String id, String name, String color, boolean visible, Trail trail, TrailFile file) {
            this.id = id;
            this.name = name;
            this.color = color;
            this.visible = visible;
            this.trail = trail;
            this.file = file;
        }

        void markDirty() {
            dirty = true;
        }
    }

    /** Shape of {@code trails.json}. */
    private static final class Meta {
        String active;
        List<MetaEntry> trails = new ArrayList<>();
    }

    private static final class MetaEntry {
        String id;
        String name;
        String color;
        boolean visible = true;
    }

    final String world;
    final String dimension;
    private final Path dir;
    private final Path recordingMarker;
    private final List<Entry> trails = new ArrayList<>();
    private Entry active;
    private boolean recording;

    private TrailSession(String world, String dimension, Path dir, Path recordingMarker) {
        this.world = world;
        this.dimension = dimension;
        this.dir = dir;
        this.recordingMarker = recordingMarker;
        this.recording = Files.exists(recordingMarker);
    }

    static TrailSession open(Path root, String world, String dimension) {
        Path worldDir = root.resolve(world);
        TrailSession session = new TrailSession(world, dimension, worldDir.resolve(dimension), worldDir.resolve("recording"));
        session.migrateSingleTrail(worldDir.resolve(dimension + ".bct"));
        session.load();
        return session;
    }

    /** Version 2.0.0 kept one trail per dimension at {@code <world>/<dimension>.bct}. */
    private void migrateSingleTrail(Path legacy) {
        Path meta = dir.resolve("trails.json");
        if (!Files.exists(legacy) || Files.exists(meta)) {
            return;
        }
        try {
            Files.createDirectories(dir);
            Files.move(legacy, dir.resolve("1.bct"));
            Meta m = new Meta();
            m.active = "1";
            MetaEntry e = new MetaEntry();
            e.id = "1";
            e.name = "Trail 1";
            e.color = PALETTE[0];
            m.trails.add(e);
            Files.writeString(meta, GSON.toJson(m));
        } catch (IOException e) {
            LOG.error("Could not migrate {}", legacy, e);
        }
    }

    private void load() {
        Meta meta = new Meta();
        Path metaFile = dir.resolve("trails.json");
        if (Files.exists(metaFile)) {
            try {
                Meta read = GSON.fromJson(Files.readString(metaFile), Meta.class);
                if (read != null && read.trails != null) {
                    meta = read;
                }
            } catch (IOException | JsonParseException e) {
                LOG.warn("Ignoring unreadable {}: {}", metaFile, e.toString());
            }
        }
        for (MetaEntry e : meta.trails) {
            if (e != null && validId(e.id) && find(e.id) == null) {
                add(e.id, e.name == null ? "Trail " + e.id : e.name, e.color == null ? PALETTE[0] : e.color, e.visible);
            }
        }
        // Points are the valuable part: a trail file the index lost still shows up.
        try (Stream<Path> files = Files.exists(dir) ? Files.list(dir) : Stream.empty()) {
            for (Path p : files.sorted().toList()) {
                String name = p.getFileName().toString();
                String id = name.endsWith(".bct") ? name.substring(0, name.length() - 4) : null;
                if (validId(id) && find(id) == null) {
                    add(id, "Recovered " + id, PALETTE[trails.size() % PALETTE.length], true);
                }
            }
        } catch (IOException e) {
            LOG.warn("Could not list {}: {}", dir, e.toString());
        }
        active = find(meta.active);
    }

    private static boolean validId(String id) {
        return id != null && id.matches("[0-9]{1,9}");
    }

    private Entry add(String id, String name, String color, boolean visible) {
        TrailFile file = new TrailFile(dir.resolve(id + ".bct"));
        Trail trail;
        try {
            trail = file.load();
        } catch (IOException e) {
            LOG.error("Could not load trail {}, starting an empty one", file.path(), e);
            trail = new Trail();
        }
        // Whatever happened since the last session (travel, teleport) is not part of the walk.
        trail.startSegment();
        Entry entry = new Entry(id, name, color, visible, trail, file);
        trails.add(entry);
        return entry;
    }

    private Entry find(String id) {
        for (Entry e : trails) {
            if (e.id.equals(id)) {
                return e;
            }
        }
        return null;
    }

    boolean matches(String world, String dimension) {
        return this.world.equals(world) && this.dimension.equals(dimension);
    }

    List<Entry> trails() {
        return Collections.unmodifiableList(trails);
    }

    /** The trail new points go into, or null if none is chosen. */
    Entry active() {
        return active;
    }

    boolean recording() {
        return recording;
    }

    /** The trail to record into right now, creating one if none is chosen. */
    Entry recordingTarget() {
        if (active == null) {
            setActive(newTrail());
        }
        return active;
    }

    Entry newTrail() {
        int next = 1;
        for (Entry e : trails) {
            next = Math.max(next, Integer.parseInt(e.id) + 1);
        }
        Entry entry = add(String.valueOf(next), "Trail " + next, PALETTE[trails.size() % PALETTE.length], true);
        saveMeta();
        return entry;
    }

    void setActive(Entry entry) {
        if (entry != null) {
            entry.trail.startSegment();
        }
        active = entry;
        saveMeta();
    }

    void setRecording(boolean on) {
        if (on == recording) {
            return;
        }
        recording = on;
        if (on && active != null) {
            active.trail.startSegment();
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

    void clear(Entry entry) {
        entry.trail.clear();
        entry.dirty = true;
        save();
    }

    void delete(Entry entry) {
        trails.remove(entry);
        if (active == entry) {
            // Otherwise the next tick would record into a brand-new trail nobody asked for.
            active = null;
            setRecording(false);
        }
        try {
            Files.deleteIfExists(entry.file.path());
        } catch (IOException e) {
            LOG.warn("Could not delete {}: {}", entry.file.path(), e.toString());
        }
        saveMeta();
    }

    /** Persists names, colors, visibility and the active trail. */
    void saveMeta() {
        Meta meta = new Meta();
        meta.active = active == null ? null : active.id;
        for (Entry e : trails) {
            MetaEntry m = new MetaEntry();
            m.id = e.id;
            m.name = e.name;
            m.color = e.color;
            m.visible = e.visible;
            meta.trails.add(m);
        }
        try {
            Files.createDirectories(dir);
            Path tmp = dir.resolve("trails.json.tmp");
            Files.writeString(tmp, GSON.toJson(meta));
            Files.move(tmp, dir.resolve("trails.json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            LOG.error("Could not save {}", dir.resolve("trails.json"), e);
        }
    }

    /** Appends new points of every changed trail. */
    void save() {
        for (Entry e : trails) {
            if (!e.dirty) {
                continue;
            }
            try {
                e.file.save(e.trail);
                e.dirty = false;
            } catch (IOException ex) {
                LOG.error("Could not save trail {}", e.file.path(), ex);
            }
        }
    }
}
