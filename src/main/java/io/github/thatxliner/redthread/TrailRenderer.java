package io.github.thatxliner.redthread;

import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.Vec3;
import io.github.thatxliner.redthread.trail.Trail;

/** Emits the nearby part of a trail as vanilla gizmos. */
final class TrailRenderer {
    private static final double ARROW_LENGTH = 1.2;
    /** Font line height; the text hangs down from its anchor by this many units of scale / 16. */
    private static final double FONT_HEIGHT = 9;
    private static final double LABEL_SCALE_PER_BLOCK = 0.06;

    private TrailRenderer() {
    }

    /** Draws {@code trail} in {@code color} with {@code label} over its first point. */
    static void render(Trail trail, String label, int lineColor, Vec3 camera, Config config) {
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

        double[] first = trail.first();
        if (first != null) {
            Vec3 start = new Vec3(first[0], first[1], first[2]);
            if (start.distanceToSqr(camera) <= config.renderDistance * config.renderDistance) {
                show(Gizmos.point(start, lineColor, 12f), onTop);
            }
            if (config.showLabels) {
                double distance = start.distanceTo(camera);
                // Grows with distance so the label stays readable from far away, like a waypoint.
                float scale = (float) Math.max(TextGizmo.Style.DEFAULT_SCALE, distance * LABEL_SCALE_PER_BLOCK);
                double lift = 0.4 + FONT_HEIGHT * scale / 16;
                Gizmos.billboardText(label + " (" + Math.round(distance) + "m)", start.add(0, lift, 0),
                        TextGizmo.Style.forColorAndCentered(lineColor).withScale(scale)).setAlwaysOnTop();
            }
        }
    }

    private static void show(GizmoProperties gizmo, boolean onTop) {
        if (onTop) {
            gizmo.setAlwaysOnTop();
        }
    }
}
