package io.github.thatxliner.redthread.trail;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrailFileTest {
    @TempDir
    Path dir;

    private static String dump(Trail t) {
        var sb = new StringBuilder();
        for (var s : t.segments()) {
            sb.append('[');
            for (int i = 0; i < s.size(); i++) {
                sb.append(s.x(i)).append(',').append(s.y(i)).append(',').append(s.z(i)).append(';');
            }
            sb.append(']');
        }
        return sb.toString();
    }

    @Test
    void recorderSkipsTinyMovesAndSplitsOnTeleport() {
        Trail t = new Trail();
        assertTrue(Recorder.offer(t, 0, 64, 0, 0.5, 16));
        assertFalse(Recorder.offer(t, 0.1, 64, 0, 0.5, 16));
        assertTrue(Recorder.offer(t, 1, 64, 0, 0.5, 16));
        assertTrue(Recorder.offer(t, 500, 64, 0, 0.5, 16));
        assertEquals(2, t.segments().size());
        assertEquals(3, t.totalPoints());
    }

    @Test
    void incrementalSavesRoundTripAcrossSegmentsAndReloads() throws IOException {
        Path p = dir.resolve("a/overworld.bct");
        Trail t = new Trail();
        TrailFile f = new TrailFile(p);
        for (int i = 0; i < 100_000; i++) {
            Recorder.offer(t, i, 12, -i * 0.5, 0.5, 16);
        }
        f.save(t);
        Recorder.offer(t, 9_999_999, -40, 3, 0.5, 16);
        Recorder.offer(t, 10_000_000, -40, 3, 0.5, 16);
        f.save(t);
        f.save(t);

        TrailFile reopened = new TrailFile(p);
        Trail loaded = reopened.load();
        assertEquals(dump(t), dump(loaded));
        assertEquals(100_002, loaded.totalPoints());

        Recorder.offer(loaded, 10_000_001, -40, 3, 0.5, 16);
        reopened.save(loaded);
        assertEquals(dump(loaded), dump(new TrailFile(p).load()));
    }

    @Test
    void crashMidWriteKeepsEverythingBeforeIt() throws IOException {
        Path p = dir.resolve("t.bct");
        Trail t = new Trail();
        TrailFile f = new TrailFile(p);
        Recorder.offer(t, 1, 2, 3, 0.5, 16);
        Recorder.offer(t, 4, 5, 6, 0.5, 16);
        f.save(t);
        Files.write(p, new byte[]{'P', 0, 0, 0}, StandardOpenOption.APPEND);

        TrailFile reopened = new TrailFile(p);
        Trail loaded = reopened.load();
        assertEquals(dump(t), dump(loaded));
        Recorder.offer(loaded, 7, 8, 9, 0.5, 16);
        reopened.save(loaded);
        assertEquals(dump(loaded), dump(new TrailFile(p).load()));
    }

    @Test
    void clearThenRecordReplacesOldFile() throws IOException {
        Path p = dir.resolve("t.bct");
        Trail t = new Trail();
        TrailFile f = new TrailFile(p);
        Recorder.offer(t, 1, 2, 3, 0.5, 16);
        Recorder.offer(t, 4, 5, 6, 0.5, 16);
        f.save(t);
        t.clear();
        Recorder.offer(t, 100, 2, 3, 0.5, 16);
        Recorder.offer(t, 101, 2, 3, 0.5, 16);
        f.save(t);
        assertEquals(dump(t), dump(new TrailFile(p).load()));
    }
}
