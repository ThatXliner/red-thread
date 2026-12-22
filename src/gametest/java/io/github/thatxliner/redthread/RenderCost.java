package io.github.thatxliner.redthread;

import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.world.phys.Vec3;
import io.github.thatxliner.redthread.trail.Trail;

/** Times the mod's per-frame CPU work for a trail, on whatever thread calls it. */
public final class RenderCost {
    private RenderCost() {
    }

    /** @return {median microseconds per frame, gizmos emitted per frame} */
    public static long[] measure(Trail trail, Vec3 camera, int frames) {
        Config config = new Config();
        long[] times = new long[frames];
        int gizmos = 0;
        for (int f = 0; f < frames; f++) {
            SimpleGizmoCollector collector = new SimpleGizmoCollector();
            try (var ignored = Gizmos.withCollector(collector)) {
                long t0 = System.nanoTime();
                TrailRenderer.render(trail, "Trail 1", 0xFF00E5FF, camera, config);
                times[f] = System.nanoTime() - t0;
            }
            gizmos = collector.drainGizmos().size();
        }
        java.util.Arrays.sort(times);
        return new long[]{times[frames / 2] / 1000, gizmos};
    }
}
