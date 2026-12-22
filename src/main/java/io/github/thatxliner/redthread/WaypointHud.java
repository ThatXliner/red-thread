package io.github.thatxliner.redthread;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Marks where each visible trail starts, like a waypoint: a colored badge with the distance under it
 * at a fixed size on screen, plus the trail's name while you look toward it.
 */
final class WaypointHud implements HudElement {
    /** Look within this many GUI pixels of a marker to read its name. */
    private static final int FOCUS_RADIUS = 24;
    private static final double LIFT = 0.8;
    private static final int BACKDROP = 0x90000000;
    /** Markers closer than this on screen are drawn as one group. */
    private static final int GROUP_RADIUS = 14;
    private static final int BADGE_GAP = 3;

    private record Marker(TrailSession.Entry entry, float x, float y, double distance) {
    }

    private final Supplier<TrailSession> session;
    private final Supplier<Boolean> visible;

    WaypointHud(Supplier<TrailSession> session, Supplier<Boolean> visible) {
        this.session = session;
        this.visible = visible;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        TrailSession s = session.get();
        Config config = RedThread.config();
        if (s == null || !visible.get() || !config.showLabels) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 eye = camera.position();
        Vector3fc forward = camera.forwardVector();
        int width = g.guiWidth();
        int height = g.guiHeight();

        List<Marker> markers = new ArrayList<>();
        for (TrailSession.Entry entry : s.trails()) {
            double[] first = entry.trail.first();
            if (!entry.visible || first == null) {
                continue;
            }
            Vec3 at = new Vec3(first[0], first[1] + LIFT, first[2]);
            Vec3 offset = at.subtract(eye);
            if (offset.x * forward.x() + offset.y * forward.y() + offset.z * forward.z() <= 0.05) {
                continue; // behind the camera
            }
            Vec3 ndc = mc.gameRenderer.projectPointToScreen(at);
            if (Math.abs(ndc.x) > 1.1 || Math.abs(ndc.y) > 1.1) {
                continue;
            }
            markers.add(new Marker(entry, (float) ((ndc.x + 1) / 2 * width), (float) ((1 - ndc.y) / 2 * height), offset.length()));
        }
        if (markers.isEmpty()) {
            return;
        }
        // Trails that start in the same place would cover each other; group them side by side.
        markers.sort(Comparator.comparingDouble(Marker::distance));
        List<List<Marker>> groups = new ArrayList<>();
        for (Marker m : markers) {
            List<Marker> group = groups.stream()
                    .filter(gr -> Math.hypot(gr.getFirst().x - m.x, gr.getFirst().y - m.y) < GROUP_RADIUS)
                    .findFirst().orElse(null);
            if (group == null) {
                groups.add(new ArrayList<>(List.of(m)));
            } else {
                group.add(m);
            }
        }
        List<Marker> focusedGroup = groups.stream()
                .filter(gr -> Math.hypot(gr.getFirst().x - width / 2.0, gr.getFirst().y - height / 2.0) < FOCUS_RADIUS)
                .min(Comparator.comparingDouble(gr -> Math.hypot(gr.getFirst().x - width / 2.0, gr.getFirst().y - height / 2.0)))
                .orElse(null);
        // Far groups first, so near ones draw on top; the one you look at goes last.
        groups.sort(Comparator.comparingDouble((List<Marker> gr) -> gr.getFirst().distance).reversed());
        if (focusedGroup != null) {
            groups.remove(focusedGroup);
            groups.add(focusedGroup);
        }
        Font font = mc.font;
        for (List<Marker> group : groups) {
            draw(g, font, group, group == focusedGroup, s);
        }
    }

    private static void draw(GuiGraphicsExtractor g, Font font, List<Marker> group, boolean focused, TrailSession s) {
        Marker anchor = group.getFirst();
        int cx = Math.round(anchor.x);
        int rowWidth = group.size() * Badge.SIZE + (group.size() - 1) * BADGE_GAP;
        int x = cx - rowWidth / 2;
        int y = Math.round(anchor.y) - Badge.SIZE / 2;
        for (Marker m : group) {
            Badge.draw(g, font, x, y, Config.argb(m.entry.color, 0xFF00E5FF), Badge.initials(m.entry.name),
                    s.recording() && s.active() == m.entry, false);
            x += Badge.SIZE + BADGE_GAP;
        }

        String distance = Math.round(anchor.distance) + "m";
        int dw = font.width(distance);
        int dx = cx - dw / 2;
        int dy = y + Badge.SIZE + 3;
        g.fill(dx - 2, dy - 1, dx + dw + 1, dy + 9, BACKDROP);
        g.text(font, distance, dx, dy, 0xFFFFFFFF, false);

        if (focused) {
            String names = String.join(", ", group.stream().map(m -> m.entry.name).toList());
            int nw = font.width(names);
            int nx = cx - nw / 2;
            int ny = y - 13;
            g.fill(nx - 3, ny - 2, nx + nw + 2, ny + 10, BACKDROP);
            g.text(font, names, nx, ny, 0xFFFFFFFF, false);
        }
    }
}
