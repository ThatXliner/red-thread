package io.github.thatxliner.redthread.gametest;

import io.github.thatxliner.redthread.RedThread;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * With Mod Menu and Cloth Config installed ({@code -PwithOptionalMods}), opens the settings screen
 * the way Mod Menu does and saves through it. Without them it checks that Mod Menu would get no screen.
 */
public class OptionalModsTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("redthread-gametest");

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (ScreenshotTour.ENABLED) {
            return;
        }
        if (!FabricLoader.getInstance().isModLoaded("modmenu")) {
            check(!FabricLoader.getInstance().isModLoaded("cloth-config"), "running without the optional mods");
            LOG.info("REDTHREAD ok: no Mod Menu or Cloth Config, plain JSON config at {}", configFile());
            return;
        }
        check(FabricLoader.getInstance().isModLoaded("cloth-config"), "Cloth Config is installed alongside Mod Menu");

        ctx.runOnClient(mc -> RedThread.config().arrowEvery = 7);
        ctx.runOnClient(mc -> mc.gui.setScreen(ModMenuAccess.settingsScreen(mc.gui.screen())));
        ctx.waitTicks(10);
        String title = ctx.computeOnClient(mc -> mc.gui.screen().getTitle().getString());
        String type = ctx.computeOnClient(mc -> mc.gui.screen().getClass().getName());
        check(title.equals("Red Thread settings") && type.startsWith("me.shedaniel.clothconfig2"),
                "Mod Menu's entry opens the Cloth Config settings screen (" + title + ", " + type + ")");
        shot(ctx, "settings-screen");
        // Hover the first option's name to show its description.
        ctx.getInput().setCursorPos(ctx.computeOnClient(mc -> mc.getWindow().getScreenWidth() * 0.16),
                ctx.computeOnClient(mc -> mc.getWindow().getScreenHeight() * 0.33));
        ctx.waitTicks(20);
        shot(ctx, "settings-tooltip");

        ctx.clickScreenButton("text.cloth-config.save_and_done");
        ctx.waitTicks(5);
        try {
            String json = Files.readString(configFile());
            check(json.contains("\"arrowEvery\": 7"), "Save & Quit writes config/redthread.json: " + json.replace('\n', ' '));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        ctx.runOnClient(mc -> {
            RedThread.config().arrowEvery = 12;
            RedThread.config().save();
        });
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("redthread.json");
    }

    /** Touches Mod Menu's API only after the check above, so this file loads without Mod Menu. */
    private static final class ModMenuAccess {
        static Screen settingsScreen(Screen parent) {
            return FabricLoader.getInstance()
                    .getEntrypointContainers("modmenu", com.terraformersmc.modmenu.api.ModMenuApi.class).stream()
                    .filter(c -> c.getProvider().getMetadata().getId().equals("redthread"))
                    .findFirst().orElseThrow(() -> new AssertionError("no modmenu entrypoint for redthread"))
                    .getEntrypoint().getModConfigScreenFactory().create(parent);
        }
    }

    private static void shot(ClientGameTestContext ctx, String name) {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("screenshots");
        ctx.getInput().pressKey(options -> options.keyScreenshot);
        ctx.waitTicks(10);
        try (Stream<Path> files = Files.list(dir)) {
            Path newest = files.filter(p -> !p.getFileName().toString().startsWith("om-"))
                    .max(Comparator.comparingLong(p -> p.toFile().lastModified())).orElseThrow();
            Files.move(newest, dir.resolve("om-" + name + ".png"));
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("FAILED: " + what);
        }
        LOG.info("REDTHREAD ok: {}", what);
    }
}
