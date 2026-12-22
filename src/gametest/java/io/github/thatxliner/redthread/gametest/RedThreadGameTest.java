package io.github.thatxliner.redthread.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import io.github.thatxliner.redthread.trail.Trail;
import io.github.thatxliner.redthread.trail.TrailFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.function.Function;
import java.util.stream.Stream;

public class RedThreadGameTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("redthread-gametest");
    private static final Function<Options, KeyMapping> TOGGLE = options -> Arrays.stream(options.keyMappings)
            .filter(k -> k.getName().equals("key.redthread.toggle")).findFirst().orElseThrow();
    private static final Function<Options, KeyMapping> VISIBLE = options -> Arrays.stream(options.keyMappings)
            .filter(k -> k.getName().equals("key.redthread.visible")).findFirst().orElseThrow();
    private static final Function<Options, KeyMapping> MENU = options -> Arrays.stream(options.keyMappings)
            .filter(k -> k.getName().equals("key.redthread.menu")).findFirst().orElseThrow();
    private static final Path ROOT = FabricLoader.getInstance().getGameDir().resolve("redthread");

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (ScreenshotTour.ENABLED) {
            return;
        }
        try {
            singleplayer(ctx);
            dedicatedServer(ctx);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void singleplayer(ClientGameTestContext ctx) throws IOException {
        TestWorldSave save;
        Path file;
        Vec3 start;
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            save = sp.getWorldSave();
            sp.getConnection().waitForChunksRender();
            start = ctx.computeOnClient(mc -> mc.player.position());
            ctx.getInput().pressKey(TOGGLE);
            ctx.waitTicks(25);
            walkCave(ctx, sp.getServer(), start, 150);
            lookBackAlongTrail(ctx, sp.getServer(), start);
            shot(ctx, "1-singleplayer-trail");
            file = onlyTrailFile("local_");
        }
        Trail first = new TrailFile(file).load();
        check(first.totalPoints() > 60, "trail saved on leaving the world: " + first.totalPoints() + " points");
        check(Files.exists(file.getParent().resolveSibling("recording")), "recording state saved");

        try (TestSingleplayerContext sp = save.open()) {
            sp.getConnection().waitForChunksRender();
            ctx.waitTicks(25);
            walkCave(ctx, sp.getServer(), start.add(10, 0, 0), 60);
            lookBackAlongTrail(ctx, sp.getServer(), start);
            shot(ctx, "2-singleplayer-after-reopen");

            ctx.getInput().pressKey(MENU);
            ctx.waitTicks(5);
            ctx.clickScreenButton("redthread.menu.new");
            ctx.getInput().typeChars("Diamond cave");
            ctx.waitTicks(5);
            shot(ctx, "2b-menu");
            ctx.clickScreenButton("gui.done");
            ctx.waitTicks(5);
            walkCave(ctx, sp.getServer(), start.add(0, 0, 14), 100);
            lookBackAlongTrail(ctx, sp.getServer(), start);
            shot(ctx, "2c-two-named-trails");

            Path configFile = FabricLoader.getInstance().getConfigDir().resolve("redthread.json");
            ctx.getInput().pressKey(MENU);
            ctx.waitTicks(5);
            ctx.clickScreenButton("redthread.menu.through_walls");
            ctx.clickScreenButton("redthread.menu.width");
            ctx.clickScreenButton("gui.done");
            ctx.waitTicks(5);
            String afterMenu = Files.readString(configFile);
            check(afterMenu.contains("\"renderThroughWalls\": false") && afterMenu.contains("\"lineWidth\": 4.0"),
                    "menu buttons turn off drawing through walls and step the line width to 4");
            shot(ctx, "2d-behind-blocks-width-4");
            ctx.runOnClient(mc -> mc.player.connection.sendCommand("redthread throughwalls on"));
            ctx.runOnClient(mc -> mc.player.connection.sendCommand("redthread width 8"));
            ctx.waitTicks(5);
            String afterCommands = Files.readString(configFile);
            check(afterCommands.contains("\"renderThroughWalls\": true") && afterCommands.contains("\"lineWidth\": 8.0"),
                    "/redthread throughwalls on and /redthread width 8 update the config");
            shot(ctx, "2e-through-walls-width-8");
            ctx.runOnClient(mc -> mc.player.connection.sendCommand("redthread width 3"));
        }
        String index = Files.readString(file.resolveSibling("trails.json"));
        check(index.contains("\"Diamond cave\"") && index.contains("\"active\": \"2\""), "menu created and named a second trail: " + index.replace('\n', ' '));
        int newTrailPoints = new TrailFile(file.resolveSibling("2.bct")).load().totalPoints();
        check(newTrailPoints > 40, "walk recorded into the new trail: " + newTrailPoints + " points");
        Trail second = new TrailFile(file).load();
        check(second.totalPoints() > first.totalPoints(), "recording resumed after reopening: "
                + first.totalPoints() + " -> " + second.totalPoints());
        check(second.segments().getFirst().x(0) == first.segments().getFirst().x(0), "old trail kept after reopening");

        Trail huge = new Trail();
        for (int i = 0; i < 1_000_000; i++) {
            double a = i * 0.004;
            huge.append(start.x + Math.cos(a) * (20 + i * 0.002), start.y + 1 + Math.sin(i * 0.01), start.z + Math.sin(a) * (20 + i * 0.002));
        }
        Files.delete(file);
        new TrailFile(file).save(huge);
        for (Vec3 where : new Vec3[]{start, start.add(2000, 0, 2000)}) {
            long[] cost = ctx.computeOnClient(mc -> io.github.thatxliner.redthread.RenderCost.measure(huge, where, 200));
            LOG.info("REDTHREAD 1,000,000-point trail, camera {} blocks from its centre: median {} us/frame, {} gizmos/frame",
                    Math.round(where.distanceTo(start)), cost[0], cost[1]);
        }
        try (TestSingleplayerContext sp = save.open()) {
            sp.getConnection().waitForChunksRender();
            ctx.runOnClient(mc -> {
                mc.options.enableVsync().set(false);
                mc.options.framerateLimit().set(260);
            });
            sp.getServer().runCommand("gamemode spectator @a");
            sp.getServer().runCommand("tp @a " + start.x + " " + (start.y + 12) + " " + start.z + " -90 35");
            ctx.waitTicks(100);
            int fps = ctx.computeOnClient(mc -> mc.getFps());
            shot(ctx, "3-million-points");
            LOG.info("REDTHREAD fps with 1,000,000-point trail shown: {}", fps);
            ctx.getInput().pressKey(VISIBLE);
            ctx.waitTicks(100);
            int hiddenFps = ctx.computeOnClient(mc -> mc.getFps());
            LOG.info("REDTHREAD fps with trail hidden: {}", hiddenFps);
            ctx.getInput().pressKey(VISIBLE);
            ctx.runOnClient(mc -> mc.options.framerateLimit().set(120));
        }
    }

    private void dedicatedServer(ClientGameTestContext ctx) throws IOException {
        try (TestDedicatedServerContext server = ctx.worldBuilder().createServer()) {
            Vec3 start;
            try (TestDedicatedServerConnection conn = server.connect()) {
                conn.waitForChunksRender();
                start = ctx.computeOnClient(mc -> mc.player.position());
                ctx.getInput().pressKey(TOGGLE);
                ctx.waitTicks(25);
                walkCave(ctx, server, start, 120);
            }
            Path file = onlyTrailFile("server_");
            int before = new TrailFile(file).load().totalPoints();
            check(before > 50, "server trail saved on disconnect: " + before + " points");

            try (TestDedicatedServerConnection conn = server.connect()) {
                conn.waitForChunksRender();
                ctx.waitTicks(25);
                walkCave(ctx, server, start.add(10, 0, 0), 40);
                lookBackAlongTrail(ctx, server, start);
                shot(ctx, "4-server-after-reconnect");
            }
            int after = new TrailFile(file).load().totalPoints();
            check(after > before, "server recording resumed after reconnect: " + before + " -> " + after);
        }
    }

    /** Walks an L-shaped path that climbs, the way a cave tunnel would. */
    private static void walkCave(ClientGameTestContext ctx, TestServerContext server, Vec3 from, int steps) {
        for (int i = 0; i < steps; i++) {
            double x = from.x + Math.min(i, steps / 2) * 0.3;
            double z = from.z + Math.max(0, i - steps / 2) * 0.3;
            double y = from.y + i * 0.03;
            server.runCommand("tp @a " + x + " " + y + " " + z);
            ctx.waitTick();
        }
    }

    private static void lookBackAlongTrail(ClientGameTestContext ctx, TestServerContext server, Vec3 start) {
        server.runCommand("tp @a " + (start.x + 30) + " " + (start.y + 6) + " " + (start.z + 25) + " 135 10");
        ctx.waitTicks(30);
    }

    /** F2 captures a normal frame; the harness's own screenshots skip the gizmo pass. */
    private static void shot(ClientGameTestContext ctx, String name) {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        ctx.getInput().pressKey(options -> options.keyScreenshot);
        ctx.waitTicks(10);
        try (Stream<Path> files = Files.list(dir)) {
            Path newest = files.filter(p -> !p.getFileName().toString().startsWith("bc-"))
                    .max(java.util.Comparator.comparingLong(p -> p.toFile().lastModified())).orElseThrow();
            Files.move(newest, dir.resolve("bc-" + name + ".png"));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static Path onlyTrailFile(String worldPrefix) throws IOException {
        try (Stream<Path> files = Files.walk(ROOT)) {
            return files.filter(p -> p.getFileName().toString().endsWith(".bct"))
                    .filter(p -> p.getFileName().toString().equals("1.bct"))
                    .filter(p -> p.getParent().getParent().getFileName().toString().startsWith(worldPrefix))
                    .findFirst().orElseThrow(() -> new AssertionError("no trail file for " + worldPrefix));
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("FAILED: " + what);
        }
        LOG.info("REDTHREAD ok: {}", what);
    }
}
