package io.github.thatxliner.redthread.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Records the README screenshots in a normally generated world: a trail into a real cave, recorded
 * across a server reconnect, plus a side passage and a surface trail for the menu.
 * Runs only with {@code ./gradlew runClientGameTest -Pscreenshots}.
 */
public class ScreenshotTour implements FabricClientGameTest {
    static final boolean ENABLED = Boolean.getBoolean("redthread.screenshots");
    private static final Logger LOG = LoggerFactory.getLogger("redthread-screenshots");
    private static final String SEED = System.getProperty("redthread.seed", "20261221");
    private static final Function<Options, KeyMapping> MENU = options -> Arrays.stream(options.keyMappings)
            .filter(k -> k.getName().equals("key.redthread.menu")).findFirst().orElseThrow();
    private static final double STEP = 0.35;

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!ENABLED) {
            return;
        }
        ctx.getInput().resizeWindow(1920, 1080);
        ctx.runOnClient(mc -> {
            mc.options.renderDistance().set(10);
            mc.options.gamma().set(1.0);
        });
        Properties props = new Properties();
        props.setProperty("view-distance", "10");
        props.setProperty("difficulty", "peaceful");
        props.setProperty("spawn-protection", "0");
        try (TestDedicatedServerContext server = ctx.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(s -> {
                    s.setSeed(SEED);
                    s.setDifficulty(Difficulty.PEACEFUL);
                    s.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
                })
                .createServer(props)) {
            server.runCommand("time set noon");
            server.runCommand("weather clear 1000000");

            List<List<BlockPos>> routes = server.computeOnServer(s -> {
                BlockPos spawn = s.overworld().getRespawnData().pos();
                CaveFinder finder = new CaveFinder(s.overworld(), spawn, 120);
                List<BlockPos> cave = finder.caveFromSurface(16, 45, 170);
                if (cave.size() < 40) {
                    throw new AssertionError("no cave from the surface near spawn with seed " + SEED + " (best was " + cave.size() + " steps)");
                }
                Set<BlockPos> onCave = new HashSet<>(cave);
                List<BlockPos> side = finder.from(cave.get(cave.size() * 2 / 5), 90,
                        p -> onCave.contains(p) ? Double.NEGATIVE_INFINITY : cave.stream().mapToDouble(c -> c.distSqr(p)).min().orElse(0),
                        false);
                List<BlockPos> surface = finder.from(cave.getFirst(), 45,
                        p -> p.distSqr(cave.getFirst()) - p.distSqr(cave.get(10)) * 0.5, true);
                for (List<BlockPos> route : List.of(cave, side)) {
                    Set<BlockPos> on = new HashSet<>(route);
                    for (int i = 6; i < route.size(); i += 7) {
                        placeTorch(s.overworld(), finder, route.get(i), on);
                    }
                }
                LOG.info("REDTHREAD cave {} steps, from {} down to {} (depth {}), side {} steps, surface {} steps",
                        cave.size(), cave.getFirst(), cave.getLast(), finder.depth(cave.getLast()), side.size(), surface.size());
                // Sees as much of the cave as the 48-block draw distance allows, through the rock.
                BlockPos mid = cave.get(cave.size() / 2);
                BlockPos overview = finder.cameraSpot(mid, 16, 44, false, p ->
                        cave.stream().anyMatch(c -> c.distSqr(p) < 8 * 8) ? Double.NEGATIVE_INFINITY
                                : cave.stream().filter(c -> c.distSqr(p) < 44 * 44).count());
                // Outside the mouth of the cave, looking in.
                BlockPos mouth = cave.getFirst();
                Vec3 inward = Vec3.atCenterOf(cave.get(Math.min(10, cave.size() - 1))).subtract(Vec3.atCenterOf(mouth)).normalize();
                BlockPos entrance = finder.cameraSpot(mouth, 6, 12, true, p -> Vec3.atCenterOf(mouth).subtract(Vec3.atCenterOf(p)).normalize().dot(inward));
                LOG.info("REDTHREAD overview camera {}, entrance camera {}", overview, entrance);
                return List.of(cave, side, surface, List.of(overview, entrance));
            });
            List<BlockPos> cave = routes.get(0);
            List<BlockPos> side = routes.get(1);
            List<BlockPos> surface = routes.get(2);
            List<Vec3> caveWalk = smooth(cave);
            int half = caveWalk.size() / 2;
            Vec3 overview = Vec3.atCenterOf(routes.get(3).get(0)).add(0, 1, 0);
            Vec3 entranceCamera = Vec3.atCenterOf(routes.get(3).get(1)).add(0, 1, 0);
            Vec3 overviewTarget = cave.stream().filter(c -> Vec3.atCenterOf(c).distanceTo(overview) < 44)
                    .map(Vec3::atCenterOf).reduce(Vec3.ZERO, Vec3::add)
                    .scale(1.0 / Math.max(1, cave.stream().filter(c -> Vec3.atCenterOf(c).distanceTo(overview) < 44).count()));

            try (TestDedicatedServerConnection conn = server.connect()) {
                ctx.waitTicks(200);
                ctx.runOnClient(mc -> hideVanillaHud());
                server.runCommand("gamemode creative @a");
                teleport(server, caveWalk.getFirst());
                ctx.waitTicks(40);
                newTrail(ctx, "Into the cave");
                walk(ctx, server, caveWalk.subList(0, half));
                overviewShot(ctx, server, overview, overviewTarget, "5a-before-reconnect");
            }
            try (TestDedicatedServerConnection conn = server.connect()) {
                ctx.waitTicks(200);
                server.runCommand("gamemode creative @a");
                teleport(server, caveWalk.get(half));
                ctx.waitTicks(40);
                walk(ctx, server, caveWalk.subList(half, caveWalk.size()));
                overviewShot(ctx, server, overview, overviewTarget, "5b-after-reconnect");

                server.runCommand("gamemode creative @a");
                teleport(server, Vec3.atBottomCenterOf(side.getFirst()));
                ctx.waitTicks(10);
                newTrail(ctx, "Side passage");
                walk(ctx, server, smooth(side));
                teleport(server, Vec3.atBottomCenterOf(surface.getFirst()));
                ctx.waitTicks(10);
                newTrail(ctx, "Way home");
                walk(ctx, server, smooth(surface));

                overviewShot(ctx, server, overview, overviewTarget, "2-through-walls");
                ctx.runOnClient(mc -> io.github.thatxliner.redthread.RedThread.config().renderThroughWalls = false);
                overviewShot(ctx, server, overview, overviewTarget, "2x-behind-rock");
                ctx.runOnClient(mc -> io.github.thatxliner.redthread.RedThread.config().renderThroughWalls = true);
                for (int pct : new int[]{45, 60, 75, 90}) {
                    // Torches sit beside every 7th cell from the 6th; stay clear of them.
                    int k = cave.size() * pct / 100 / 7 * 7 + 2;
                    BlockPos at = cave.get(k);
                    BlockPos back = cave.get(Math.max(0, k - 14));
                    look(ctx, server, Vec3.atBottomCenterOf(at).add(0, 1.4, 0), Vec3.atBottomCenterOf(back).add(0, 0.6, 0), 30);
                    shot(ctx, "1-cave-" + pct);
                }
                look(ctx, server, entranceCamera, Vec3.atBottomCenterOf(cave.getFirst()).add(0, 0.5, 0), 30);
                shot(ctx, "3-entrance");
                look(ctx, server, Vec3.atBottomCenterOf(cave.get(cave.size() * 3 / 4)).add(0, 1.4, 0),
                        Vec3.atBottomCenterOf(cave.get(cave.size() / 2)), 20);
                ctx.getInput().pressKey(MENU);
                ctx.waitTicks(10);
                shot(ctx, "4-menu");
                ctx.runOnClient(mc -> mc.gui.setScreen(null));
            }
        }
    }

    /** Like F1, but keeps Red Thread's own markers on screen. */
    private static void hideVanillaHud() {
        for (net.minecraft.resources.Identifier id : List.of(VanillaHudElements.CHAT, VanillaHudElements.HOTBAR,
                VanillaHudElements.HEALTH_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.ARMOR_BAR,
                VanillaHudElements.AIR_BAR, VanillaHudElements.MOUNT_HEALTH, VanillaHudElements.INFO_BAR,
                VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.CROSSHAIR, VanillaHudElements.SPECTATOR_MENU,
                VanillaHudElements.SPECTATOR_TOOLTIP, VanillaHudElements.HELD_ITEM_TOOLTIP,
                VanillaHudElements.OVERLAY_MESSAGE, VanillaHudElements.MOB_EFFECTS, VanillaHudElements.SUBTITLES,
                VanillaHudElements.TITLE_AND_SUBTITLE, VanillaHudElements.BOSS_BAR)) {
            HudElementRegistry.removeElement(id);
        }
    }

    private static void placeTorch(net.minecraft.server.level.ServerLevel level, CaveFinder finder, BlockPos at, Set<BlockPos> route) {
        for (BlockPos n : new BlockPos[]{at.east(), at.west(), at.north(), at.south()}) {
            if (!route.contains(n) && finder.walkable(n)) {
                level.setBlock(n, Blocks.TORCH.defaultBlockState(), 3);
                return;
            }
        }
    }

    /** Cell centres with the stair-steps of grid movement averaged out, as a person would walk it. */
    private static List<Vec3> smooth(List<BlockPos> cells) {
        List<Vec3> out = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            double x = 0, z = 0;
            int n = 0;
            for (int j = Math.max(0, i - 2); j <= Math.min(cells.size() - 1, i + 2); j++) {
                x += cells.get(j).getX() + 0.5;
                z += cells.get(j).getZ() + 0.5;
                n++;
            }
            double y = 0;
            for (int j = Math.max(0, i - 2); j <= Math.min(cells.size() - 1, i + 2); j++) {
                y += cells.get(j).getY();
            }
            out.add(new Vec3(x / n, y / n, z / n));
        }
        return out;
    }

    private static void walk(ClientGameTestContext ctx, TestServerContext server, List<Vec3> points) {
        for (int i = 0; i + 1 < points.size(); i++) {
            Vec3 a = points.get(i);
            Vec3 b = points.get(i + 1);
            int steps = Math.max(1, (int) Math.ceil(a.distanceTo(b) / STEP));
            for (int s = 0; s < steps; s++) {
                teleport(server, a.lerp(b, (double) s / steps));
                ctx.waitTick();
            }
        }
        ctx.waitTicks(5);
    }

    private static void teleport(TestServerContext server, Vec3 p) {
        server.runCommand(String.format(java.util.Locale.ROOT, "tp @a %.3f %.3f %.3f", p.x, p.y, p.z));
    }

    private static void look(ClientGameTestContext ctx, TestServerContext server, Vec3 eye, Vec3 target, int settleTicks) {
        server.runCommand("gamemode spectator @a");
        // tp places the feet; spectators' eyes are 1.62 above them.
        server.runCommand(String.format(java.util.Locale.ROOT, "tp @a %.3f %.3f %.3f facing %.3f %.3f %.3f",
                eye.x, eye.y - 1.62, eye.z, target.x, target.y, target.z));
        ctx.waitTicks(settleTicks);
    }

    /** The overview spot is an unlit pocket in the rock; night vision shows the rock between it and the trail. */
    private static void overviewShot(ClientGameTestContext ctx, TestServerContext server, Vec3 eye, Vec3 target, String name) {
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        look(ctx, server, eye, target, 60);
        shot(ctx, name);
        server.runCommand("effect clear @a");
    }

    private static void newTrail(ClientGameTestContext ctx, String name) {
        ctx.getInput().pressKey(MENU);
        ctx.waitTicks(5);
        ctx.clickScreenButton("redthread.menu.new");
        ctx.getInput().typeChars(name);
        ctx.clickScreenButton("gui.done");
        ctx.waitTicks(25);
    }

    private static void shot(ClientGameTestContext ctx, String name) {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        ctx.getInput().pressKey(options -> options.keyScreenshot);
        ctx.waitTicks(10);
        try (Stream<Path> files = Files.list(dir)) {
            Path newest = files.filter(p -> !p.getFileName().toString().startsWith("rt-"))
                    .max(Comparator.comparingLong(p -> p.toFile().lastModified())).orElseThrow();
            Files.move(newest, dir.resolve("rt-" + name + ".png"));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
