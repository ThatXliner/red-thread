package tech.encrusted.breadcrumbs;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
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
import tech.encrusted.breadcrumbs.trail.Recorder;
import tech.encrusted.breadcrumbs.trail.Trail;

import java.nio.file.Path;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class Breadcrumbs implements ClientModInitializer {
    /** A larger jump in one tick is a teleport or respawn, so the trail breaks instead of joining. */
    private static final double MAX_STEP = 8;
    private static final int SAVE_INTERVAL_TICKS = 100;
    /** Position packets settle during the first ticks after joining; don't record a bogus spawn point. */
    private static final int JOIN_SETTLE_TICKS = 20;
    private static final double Y_OFFSET = 0.1;

    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("breadcrumbs", "breadcrumbs"));
    private static final KeyMapping TOGGLE_RECORDING = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.breadcrumbs.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_RBRACKET, CATEGORY));
    private static final KeyMapping TOGGLE_VISIBLE = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.breadcrumbs.visible", InputConstants.Type.KEYBOARD, InputConstants.KEY_LBRACKET, CATEGORY));

    private Config config;
    private Path root;
    private TrailSession session;
    private boolean visible = true;
    private int ticksInWorld;

    @Override
    public void onInitializeClient() {
        FabricLoader loader = FabricLoader.getInstance();
        config = Config.load(loader.getConfigDir().resolve("breadcrumbs.json"));
        root = loader.getGameDir().resolve("breadcrumbs");

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> ticksInWorld = 0);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> closeSession());
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> closeSession());
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            if (visible && session != null && !session.trail.isEmpty()) {
                Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
                TrailRenderer.render(session.trail, camera, config);
            }
        });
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
            mc.player.sendOverlayMessage(Component.translatable(visible ? "breadcrumbs.shown" : "breadcrumbs.hidden"));
        }

        ticksInWorld++;
        if (session.recording() && ticksInWorld > JOIN_SETTLE_TICKS && mc.player.isAlive() && !mc.player.isSpectator()) {
            Vec3 p = mc.player.position();
            if (Recorder.offer(session.trail, p.x, p.y + Y_OFFSET, p.z, config.pointSpacing, MAX_STEP)) {
                session.markDirty();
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
            mc.player.sendOverlayMessage(Component.translatable(on ? "breadcrumbs.recording" : "breadcrumbs.stopped"));
        }
    }

    private void closeSession() {
        if (session != null) {
            session.save();
            session = null;
        }
    }

    private LiteralArgumentBuilder<FabricClientCommandSource> command() {
        return literal("breadcrumbs")
                .executes(ctx -> status(ctx.getSource()))
                .then(literal("start").executes(ctx -> withSession(ctx.getSource(), () -> setRecording(true, ctx.getSource().getClient()))))
                .then(literal("stop").executes(ctx -> withSession(ctx.getSource(), () -> setRecording(false, ctx.getSource().getClient()))))
                .then(literal("show").executes(ctx -> { visible = true; return 1; }))
                .then(literal("hide").executes(ctx -> { visible = false; return 1; }))
                .then(literal("clear").executes(ctx -> withSession(ctx.getSource(), () -> {
                    session.clear();
                    ctx.getSource().sendFeedback(Component.translatable("breadcrumbs.cleared"));
                })));
    }

    private int withSession(FabricClientCommandSource source, Runnable action) {
        if (session == null) {
            source.sendError(Component.translatable("breadcrumbs.no_world"));
            return 0;
        }
        action.run();
        return 1;
    }

    private int status(FabricClientCommandSource source) {
        return withSession(source, () -> {
            Trail trail = session.trail;
            double length = 0;
            for (Trail.Segment s : trail.segments()) {
                for (int i = 0; i + 1 < s.size(); i++) {
                    length += Math.sqrt(Math.pow(s.x(i + 1) - s.x(i), 2) + Math.pow(s.y(i + 1) - s.y(i), 2) + Math.pow(s.z(i + 1) - s.z(i), 2));
                }
            }
            String toStart = "-";
            if (!trail.isEmpty()) {
                Trail.Segment first = trail.segments().getFirst();
                toStart = String.valueOf(Math.round(source.getPosition().distanceTo(new Vec3(first.x(0), first.y(0), first.z(0)))));
            }
            source.sendFeedback(Component.translatable("breadcrumbs.status",
                    Component.translatable(session.recording() ? "breadcrumbs.on" : "breadcrumbs.off"),
                    trail.totalPoints(), Math.round(length), toStart));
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
