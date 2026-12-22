package io.github.thatxliner.redthread.trail;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Append-only trail log, so saving a huge trail only writes the points added since the last
 * save. Layout: the magic header, then records. {@code 'S'} starts a segment, {@code 'P'} is
 * followed by three big-endian doubles. A record cut short by a crash is ignored on load.
 */
public final class TrailFile {
    private static final int MAGIC = 0x42435431; // "BCT1"
    private static final byte SEGMENT = 'S';
    private static final byte POINT = 'P';

    private final Path path;
    private int savedSegments;
    private int savedPointsInLastSegment;
    private int savedClears;

    public TrailFile(Path path) {
        this.path = path;
    }

    public Path path() {
        return path;
    }

    public Trail load() throws IOException {
        Trail trail = new Trail();
        savedSegments = 0;
        savedPointsInLastSegment = 0;
        savedClears = trail.clears();
        if (!Files.exists(path)) {
            return trail;
        }
        long validBytes = 4;
        try (InputStream raw = Files.newInputStream(path);
             DataInputStream in = new DataInputStream(new BufferedInputStream(raw, 1 << 16))) {
            if (in.readInt() != MAGIC) {
                throw new IOException("Not a Red Thread trail file: " + path);
            }
            while (true) {
                int type = in.read();
                if (type == -1) {
                    break;
                }
                if (type == SEGMENT) {
                    trail.startSegment();
                    savedSegments++;
                    savedPointsInLastSegment = 0;
                    validBytes += 1;
                } else if (type == POINT) {
                    double x = in.readDouble(), y = in.readDouble(), z = in.readDouble();
                    trail.append(x, y, z);
                    savedPointsInLastSegment++;
                    validBytes += 25;
                } else {
                    break;
                }
            }
        } catch (EOFException truncatedTail) {
            // A crash mid-append leaves a partial record; everything before it is intact.
        }
        if (validBytes < Files.size(path)) {
            try (var channel = java.nio.channels.FileChannel.open(path, StandardOpenOption.WRITE)) {
                channel.truncate(validBytes);
            }
        }
        return trail;
    }

    /** Writes whatever {@code trail} gained since the last load or save. */
    public void save(Trail trail) throws IOException {
        var segments = trail.segments();
        if (trail.clears() != savedClears) {
            rewrite(trail);
            return;
        }
        boolean fresh = !Files.exists(path);
        if (fresh) {
            Files.createDirectories(path.getParent());
        }
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(
                Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.APPEND), 1 << 16))) {
            if (fresh) {
                out.writeInt(MAGIC);
            }
            for (int s = Math.max(savedSegments - 1, 0); s < segments.size(); s++) {
                Trail.Segment seg = segments.get(s);
                int from = 0;
                if (s == savedSegments - 1) {
                    from = savedPointsInLastSegment;
                } else {
                    out.writeByte(SEGMENT);
                }
                for (int i = from; i < seg.size(); i++) {
                    out.writeByte(POINT);
                    out.writeDouble(seg.x(i));
                    out.writeDouble(seg.y(i));
                    out.writeDouble(seg.z(i));
                }
            }
        }
        savedSegments = segments.size();
        savedPointsInLastSegment = segments.isEmpty() ? 0 : segments.getLast().size();
    }

    /** Replaces the file with exactly {@code trail}. Used after a clear. */
    public void rewrite(Trail trail) throws IOException {
        Files.deleteIfExists(path);
        savedSegments = 0;
        savedPointsInLastSegment = 0;
        savedClears = trail.clears();
        if (!trail.isEmpty()) {
            save(trail);
        }
    }
}
