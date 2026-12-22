package io.github.thatxliner.redthread;

import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import io.github.thatxliner.redthread.trail.Trail;

/** Emits the nearby part of a trail as vanilla gizmos. */
final class TrailRenderer {
    private static final double ARROW_LENGTH = 1.2;

    private TrailRenderer() {
    }

    /** Draws the nearby part of {@code trail} in {@code lineColor}. */
    static void render(Trail trail, int lineColor, Vec3 camera, Config config) {
        int arrowColor = Config.argb(config.arrowColor, 0xFFFFD000);
        boolean onTop = config.renderThroughWalls;

        trail.forEachEdgeNear(camera.x, camera.y, camera.z, config.renderDistance, (s, i) -> {
            Vec3 a = new Vec3(s.x(i), s.y(i), s.z(i));
            Vec3 b = new Vec3(s.x(i + 1), s.y(i + 1), s.z(i + 1));
            show(Gizmos.line(a, b, lineColor, config.lineWidth), onTop);
            if ((i + 1) % config.arrowEvery == 0) {
                Vec3 back = a.subtract(b);
                if (back.lengthSqr() > 1e-6) {
                    show(Gizmos.arrow(b, b.add(back.normalize().scale(ARROW_LENGTH)), arrowColor, config.lineWidth), onTop);
                }
            }
        });

        // The start is marked on screen by WaypointHud; a dot here anchors it in the world.
        double[] first = trail.first();
        if (first != null) {
            Vec3 start = new Vec3(first[0], first[1], first[2]);
            if (start.distanceToSqr(camera) <= config.renderDistance * config.renderDistance) {
                show(Gizmos.point(start, lineColor, 8f), onTop);
            }
        }
    }

    private static void show(GizmoProperties gizmo, boolean onTop) {
        if (onTop) {
            gizmo.setAlwaysOnTop();
        }
    }
}
