package io.github.thatxliner.redthread;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import io.github.thatxliner.redthread.trail.Trail;
import io.github.thatxliner.redthread.trail.TrailFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TrailSessionTest {
    @TempDir
    Path root;

    @Test
    void upgradesASingleTrailFromVersion200() throws Exception {
        Trail old = new Trail();
        for (int i = 0; i < 50; i++) {
            old.append(i, 64, 0);
        }
        new TrailFile(root.resolve("local_w/minecraft_overworld.bct")).save(old);
        Files.writeString(root.resolve("local_w/recording"), "");

        TrailSession s = TrailSession.open(root, "local_w", "minecraft_overworld");

        assertEquals(1, s.trails().size());
        assertEquals("Trail 1", s.trails().getFirst().name);
        assertEquals(50, s.trails().getFirst().trail.totalPoints());
        assertSame(s.trails().getFirst(), s.active());
        assertTrue(s.recording());
        assertFalse(Files.exists(root.resolve("local_w/minecraft_overworld.bct")));
    }

    @Test
    void namesColorsVisibilityAndPointsSurviveReopening() {
        TrailSession s = TrailSession.open(root, "w", "d");
        TrailSession.Entry mine = s.recordingTarget();
        mine.trail.append(1, 2, 3);
        mine.trail.append(4, 6, 3);
        mine.markDirty();
        TrailSession.Entry other = s.newTrail();
        other.name = "Diamond cave";
        other.color = TrailSession.PALETTE[3];
        other.visible = false;
        s.setActive(other);
        s.save();

        TrailSession again = TrailSession.open(root, "w", "d");

        assertEquals(2, again.trails().size());
        TrailSession.Entry first = again.trails().get(0);
        TrailSession.Entry second = again.trails().get(1);
        assertEquals(2, first.trail.totalPoints());
        assertEquals(5.0, first.trail.length(), 1e-9);
        assertEquals("Diamond cave", second.name);
        assertEquals(TrailSession.PALETTE[3], second.color);
        assertFalse(second.visible);
        assertSame(second, again.active());
    }

    @Test
    void recordingKeepsGoingIntoTheSameTrailAfterRejoining() {
        TrailSession s = TrailSession.open(root, "w", "d");
        s.setRecording(true);
        s.recordingTarget().trail.append(0, 0, 0);
        s.recordingTarget().markDirty();
        s.save();

        TrailSession again = TrailSession.open(root, "w", "d");

        assertEquals("1", again.recordingTarget().id);
        assertEquals(1, again.trails().size());
    }

    @Test
    void deletingRemovesPointsAndTheActiveChoice() {
        TrailSession s = TrailSession.open(root, "w", "d");
        s.setRecording(true);
        TrailSession.Entry e = s.recordingTarget();
        e.trail.append(0, 0, 0);
        e.markDirty();
        s.save();
        s.delete(e);
        assertFalse(s.recording());

        TrailSession again = TrailSession.open(root, "w", "d");
        assertTrue(again.trails().isEmpty());
        assertNull(again.active());
    }

    @Test
    void aTrailFileMissingFromTheIndexIsRecovered() throws Exception {
        Trail t = new Trail();
        t.append(0, 0, 0);
        new TrailFile(root.resolve("w/d/7.bct")).save(t);
        Files.writeString(root.resolve("w/d/trails.json"), "{ not json");

        TrailSession s = TrailSession.open(root, "w", "d");

        assertEquals(1, s.trails().size());
        assertEquals("7", s.trails().getFirst().id);
        assertEquals(1, s.trails().getFirst().trail.totalPoints());
        assertEquals("8", s.newTrail().id);
    }
}
