package io.github.thatxliner.redthread;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import io.github.thatxliner.redthread.trail.Recorder;
import io.github.thatxliner.redthread.trail.Trail;

import java.nio.file.Path;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class RedThread implements ClientModInitializer {
    /** A larger jump in one tick is a teleport or respawn, so the trail breaks instead of joining. */
    private static final double MAX_STEP = 8;
    private static final int SAVE_INTERVAL_TICKS = 100;
    /** Position packets settle during the first ticks after joining; don't record a bogus spawn point. */
    private static final int JOIN_SETTLE_TICKS = 20;
    private static final double Y_OFFSET = 0.1;

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("redthread", "redthread"));
    private static final KeyMapping TOGGLE_RECORDING = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.redthread.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_RBRACKET, CATEGORY));
    private static final KeyMapping TOGGLE_VISIBLE = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.redthread.visible", InputConstants.Type.KEYBOARD, InputConstants.KEY_LBRACKET, CATEGORY));
    private static final KeyMapping OPEN_MENU = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.redthread.menu", InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), CATEGORY));

    private static Config config;
    private Path root;
    private TrailSession session;
    private boolean visible = true;
    private int ticksInWorld;
    /** Set by the key or /redthread menu; opened from the tick, once chat has closed. */
    private boolean openMenu;

    /** The live settings, for the optional settings screen. */
    public static Config config() {
        return config;
    }

    @Override
    public void onInitializeClient() {
        FabricLoader loader = FabricLoader.getInstance();
        LegacyFiles.migrate(loader.getGameDir(), loader.getConfigDir());
        config = Config.load(loader.getConfigDir().resolve("redthread.json"));
        root = loader.getGameDir().resolve("redthread");

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> ticksInWorld = 0);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> closeSession());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> closeSession());
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            if (visible && session != null) {
                Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
                for (TrailSession.Entry entry : session.trails()) {
                    if (entry.visible && !entry.trail.isEmpty()) {
                        TrailRenderer.render(entry.trail, Config.argb(entry.color, 0xFF00E5FF), camera, config);
                    }
                }
            }
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR,
                Identifier.fromNamespaceAndPath("redthread", "waypoints"), new WaypointHud(() -> session, () -> visible));
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(command()));
    }

    private void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return;
        }
        String world = worldKey(mc);
        String dimension = sanitize(mc.level.dimension().identifier().toString());
        if (session == null || !session.matches(world, dimension)) {
            closeSession();
            session = TrailSession.open(root, world, dimension);
        }

        while (TOGGLE_RECORDING.consumeClick()) {
            setRecording(!session.recording(), mc);
        }
        while (TOGGLE_VISIBLE.consumeClick()) {
            visible = !visible;
            mc.player.sendOverlayMessage(Component.translatable(visible ? "redthread.shown" : "redthread.hidden"));
        }
        while (OPEN_MENU.consumeClick()) {
            openMenu = true;
        }
        if (openMenu && mc.gui.screen() == null) {
            openMenu = false;
            mc.gui.setScreen(new TrailsScreen(session));
        }

        ticksInWorld++;
        if (session.recording() && ticksInWorld > JOIN_SETTLE_TICKS && mc.player.isAlive() && !mc.player.isSpectator()) {
            Vec3 p = mc.player.position();
            TrailSession.Entry target = session.recordingTarget();
            if (Recorder.offer(target.trail, p.x, p.y + Y_OFFSET, p.z, config.pointSpacing, MAX_STEP)) {
                target.markDirty();
            }
        }
        if (ticksInWorld % SAVE_INTERVAL_TICKS == 0) {
            session.save();
        }
    }

    private void setRecording(boolean on, Minecraft mc) {
        session.setRecording(on);
        session.save();
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.translatable(on ? "redthread.recording" : "redthread.stopped"));
        }
    }

    private void closeSession() {
        if (session != null) {
            session.save();
            session = null;
        }
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> command() {
        return literal("redthread")
                .executes(ctx -> status(ctx.getSource()))
                .then(literal("menu").executes(ctx -> withSession(ctx.getSource(), () -> openMenu = true)))
                .then(literal("start").executes(ctx -> withSession(ctx.getSource(), () -> setRecording(true, ctx.getSource().getClient()))))
                .then(literal("stop").executes(ctx -> withSession(ctx.getSource(), () -> setRecording(false, ctx.getSource().getClient()))))
                .then(literal("show").executes(ctx -> { visible = true; return 1; }))
                .then(literal("hide").executes(ctx -> { visible = false; return 1; }))
                .then(literal("clear").executes(ctx -> withSession(ctx.getSource(), () -> {
                    if (session.active() != null) {
                        session.clear(session.active());
                    }
                    ctx.getSource().sendFeedback(Component.translatable("redthread.cleared"));
                })))
                .then(literal("throughwalls")
                        .then(literal("on").executes(ctx -> setThroughWalls(ctx.getSource(), true)))
                        .then(literal("off").executes(ctx -> setThroughWalls(ctx.getSource(), false))))
                .then(literal("width").then(argument("width",
                                FloatArgumentType.floatArg(Config.MIN_LINE_WIDTH, Config.MAX_LINE_WIDTH))
                        .executes(ctx -> {
                            config.lineWidth = FloatArgumentType.getFloat(ctx, "width");
                            config.save();
                            ctx.getSource().sendFeedback(Component.translatable("redthread.width", config.lineWidth));
                            return 1;
                        })));
    }

    private static int setThroughWalls(FabricClientCommandSource source, boolean on) {
        config.renderThroughWalls = on;
        config.save();
        source.sendFeedback(Component.translatable(on ? "redthread.through_walls.on" : "redthread.through_walls.off"));
        return 1;
    }

    private int withSession(FabricClientCommandSource source, Runnable action) {
        if (session == null) {
            source.sendError(Component.translatable("redthread.no_world"));
            return 0;
        }
        action.run();
        return 1;
    }

    private int status(FabricClientCommandSource source) {
        return withSession(source, () -> {
            TrailSession.Entry entry = session.active();
            String name = entry == null ? "-" : entry.name;
            Trail trail = entry == null ? new Trail() : entry.trail;
            double[] start = trail.first();
            String toStart = start == null ? "-"
                    : String.valueOf(Math.round(source.getPosition().distanceTo(new Vec3(start[0], start[1], start[2]))));
            source.sendFeedback(Component.translatable("redthread.status",
                    Component.translatable(session.recording() ? "redthread.on" : "redthread.off"),
                    name, trail.totalPoints(), Math.round(trail.length()), toStart));
        });
    }

    private static String worldKey(Minecraft mc) {
        IntegratedServer local = mc.getSingleplayerServer();
        if (local != null) {
            Path save = local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            return "local_" + sanitize(String.valueOf(save.getFileName()));
        }
        ServerData server = mc.getCurrentServer();
        return server != null ? "server_" + sanitize(server.ip) : "unknown";
    }

    private static String sanitize(String s) {
        return s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
    }
}
