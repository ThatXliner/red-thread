package tech.encrusted.breadcrumbs;

import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import tech.encrusted.breadcrumbs.trail.Trail;

/** Emits the nearby part of a trail as vanilla gizmos. */
final class TrailRenderer {
    private static final double ARROW_LENGTH = 1.2;

    private TrailRenderer() {
    }

    static void render(Trail trail, Vec3 camera, Config config) {
        int lineColor = Config.argb(config.lineColor, 0xFF00E5FF);
        int arrowColor = Config.argb(config.arrowColor, 0xFFFFD000);
        int startColor = Config.argb(config.startColor, 0xFF40FF40);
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

        Trail.Segment first = trail.segments().isEmpty() ? null : trail.segments().getFirst();
        if (first != null && first.size() > 0) {
            Vec3 start = new Vec3(first.x(0), first.y(0), first.z(0));
            if (start.distanceToSqr(camera) <= config.renderDistance * config.renderDistance) {
                show(Gizmos.point(start, startColor, 12f), onTop);
            }
        }
    }

    private static void show(GizmoProperties gizmo, boolean onTop) {
        if (onTop) {
            gizmo.setAlwaysOnTop();
        }
    }
}
