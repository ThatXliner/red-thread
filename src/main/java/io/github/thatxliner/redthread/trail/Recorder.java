package io.github.thatxliner.redthread.trail;

/** Decides which player positions become trail points. */
public final class Recorder {
    private Recorder() {
    }

    /**
     * Appends the position if it is at least {@code spacing} blocks from the newest point. A move
     * longer than {@code gap} starts a new segment instead of joining the two points.
     *
     * @return whether a point was appended
     */
    public static boolean offer(Trail trail, double x, double y, double z, double spacing, double gap) {
        double[] last = trail.last();
        if (last != null) {
            double dx = x - last[0], dy = y - last[1], dz = z - last[2];
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < spacing * spacing) {
                return false;
            }
            if (distSq > gap * gap) {
                trail.startSegment();
            }
        }
        trail.append(x, y, z);
        return true;
    }
}
