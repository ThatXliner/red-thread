package io.github.thatxliner.redthread.trail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Every point recorded in one dimension, oldest first. A new segment starts whenever the player
 * jumps further than a walk could cover (teleport, respawn, ender pearl), so no line is drawn
 * across the gap. Nothing is ever dropped except by {@link #clear()}.
 */
public final class Trail {
    private final List<Segment> segments = new ArrayList<>();
    private int totalPoints;
    private int clears;
    private double length;

    public List<Segment> segments() {
        return Collections.unmodifiableList(segments);
    }

    public int totalPoints() {
        return totalPoints;
    }

    public boolean isEmpty() {
        return totalPoints == 0;
    }

    public void startSegment() {
        if (segments.isEmpty() || segments.getLast().size() > 0) {
            segments.add(new Segment());
        }
    }

    public void append(double x, double y, double z) {
        if (segments.isEmpty()) {
            segments.add(new Segment());
        }
        Segment last = segments.getLast();
        int n = last.size();
        if (n > 0) {
            length += Math.sqrt(Math.pow(x - last.x(n - 1), 2) + Math.pow(y - last.y(n - 1), 2) + Math.pow(z - last.z(n - 1), 2));
        }
        last.add(x, y, z);
        totalPoints++;
    }

    /** Walked distance in blocks, not counting the gaps between segments. */
    public double length() {
        return length;
    }

    public void clear() {
        segments.clear();
        totalPoints = 0;
        length = 0;
        clears++;
    }

    /** Bumped by every {@link #clear()}, so a saver can tell its appended data went stale. */
    public int clears() {
        return clears;
    }

    /** The oldest recorded point, or {@code null} for an empty trail. */
    public double[] first() {
        for (Segment s : segments) {
            if (s.size() > 0) {
                return new double[]{s.x(0), s.y(0), s.z(0)};
            }
        }
        return null;
    }

    /** The newest recorded point, or {@code null} for an empty trail. */
    public double[] last() {
        for (int i = segments.size() - 1; i >= 0; i--) {
            Segment s = segments.get(i);
            if (s.size() > 0) {
                int n = s.size() - 1;
                return new double[]{s.x(n), s.y(n), s.z(n)};
            }
        }
        return null;
    }

    public interface EdgeVisitor {
        void edge(Segment segment, int from);
    }

    /**
     * Visits every edge {@code (from, from + 1)} with at least one end within {@code radius} of the
     * given point. Whole blocks of points whose bounding box is out of range are skipped, so the
     * cost tracks what is nearby rather than the length of the trail.
     */
    public void forEachEdgeNear(double cx, double cy, double cz, double radius, EdgeVisitor visitor) {
        double r2 = radius * radius;
        for (Segment s : segments) {
            int blocks = (s.size + Segment.BLOCK - 1) / Segment.BLOCK;
            boolean previousScanned = false;
            for (int b = 0; b < blocks; b++) {
                if (s.blockDistanceSq(b, cx, cy, cz) > r2) {
                    previousScanned = false;
                    continue;
                }
                int start = b * Segment.BLOCK;
                // The edge entering this block starts in the previous one; visit it unless that block already did.
                if (b > 0 && !previousScanned) {
                    start--;
                }
                previousScanned = true;
                int end = Math.min((b + 1) * Segment.BLOCK, s.size - 1);
                for (int i = start; i < end; i++) {
                    if (s.distanceSq(i, cx, cy, cz) <= r2 || s.distanceSq(i + 1, cx, cy, cz) <= r2) {
                        visitor.edge(s, i);
                    }
                }
            }
        }
    }

    public static final class Segment {
        static final int BLOCK = 64;

        private double[] coords = new double[3 * BLOCK];
        /** Per block of {@link #BLOCK} points: minX, minY, minZ, maxX, maxY, maxZ. */
        private double[] bounds = new double[6];
        private int size;

        public int size() {
            return size;
        }

        public double x(int i) {
            return coords[3 * i];
        }

        public double y(int i) {
            return coords[3 * i + 1];
        }

        public double z(int i) {
            return coords[3 * i + 2];
        }

        void add(double x, double y, double z) {
            if (3 * size + 3 > coords.length) {
                coords = Arrays.copyOf(coords, coords.length * 2);
            }
            coords[3 * size] = x;
            coords[3 * size + 1] = y;
            coords[3 * size + 2] = z;

            int b = size / BLOCK;
            if (6 * b + 6 > bounds.length) {
                bounds = Arrays.copyOf(bounds, bounds.length * 2);
            }
            int o = 6 * b;
            if (size % BLOCK == 0) {
                bounds[o] = bounds[o + 3] = x;
                bounds[o + 1] = bounds[o + 4] = y;
                bounds[o + 2] = bounds[o + 5] = z;
            } else {
                bounds[o] = Math.min(bounds[o], x);
                bounds[o + 1] = Math.min(bounds[o + 1], y);
                bounds[o + 2] = Math.min(bounds[o + 2], z);
                bounds[o + 3] = Math.max(bounds[o + 3], x);
                bounds[o + 4] = Math.max(bounds[o + 4], y);
                bounds[o + 5] = Math.max(bounds[o + 5], z);
            }
            size++;
        }

        double distanceSq(int i, double cx, double cy, double cz) {
            double dx = x(i) - cx, dy = y(i) - cy, dz = z(i) - cz;
            return dx * dx + dy * dy + dz * dz;
        }

        double blockDistanceSq(int b, double cx, double cy, double cz) {
            int o = 6 * b;
            double dx = Math.max(0, Math.max(bounds[o] - cx, cx - bounds[o + 3]));
            double dy = Math.max(0, Math.max(bounds[o + 1] - cy, cy - bounds[o + 4]));
            double dz = Math.max(0, Math.max(bounds[o + 2] - cz, cz - bounds[o + 5]));
            return dx * dx + dy * dy + dz * dz;
        }
    }
}
