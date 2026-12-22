package io.github.thatxliner.redthread.trail;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TrailQueryTest {
    private static List<String> bruteForce(Trail t, double cx, double cy, double cz, double r) {
        List<String> out = new ArrayList<>();
        for (int si = 0; si < t.segments().size(); si++) {
            var s = t.segments().get(si);
            for (int i = 0; i + 1 < s.size(); i++) {
                if (s.distanceSq(i, cx, cy, cz) <= r * r || s.distanceSq(i + 1, cx, cy, cz) <= r * r) {
                    out.add(si + ":" + i);
                }
            }
        }
        return out;
    }

    @Test
    void matchesBruteForceOnRandomWalks() {
        Random rnd = new Random(42);
        Trail t = new Trail();
        double x = 0, y = 64, z = 0;
        for (int i = 0; i < 20_000; i++) {
            x += rnd.nextGaussian();
            y += rnd.nextGaussian() * 0.3;
            z += rnd.nextGaussian();
            if (rnd.nextInt(3000) == 0) {
                x += 1000;
            }
            Recorder.offer(t, x, y, z, 0.5, 16);
        }
        for (int q = 0; q < 200; q++) {
            double cx = rnd.nextGaussian() * 80, cy = 64 + rnd.nextGaussian() * 5, cz = rnd.nextGaussian() * 80;
            double r = 1 + rnd.nextDouble() * 40;
            List<String> got = new ArrayList<>();
            t.forEachEdgeNear(cx, cy, cz, r, (seg, from) -> got.add(t.segments().indexOf(seg) + ":" + from));
            assertEquals(bruteForce(t, cx, cy, cz, r), got);
        }
    }
}
