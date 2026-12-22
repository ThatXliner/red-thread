package io.github.thatxliner.redthread.compat;

import io.github.thatxliner.redthread.Config;
import io.github.thatxliner.redthread.RedThread;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * The settings screen. Every Cloth Config reference lives in this class, and only
 * {@link ModMenuIntegration} reaches it, after checking that Cloth Config is installed.
 */
final class ClothSettingsScreen {
    private ClothSettingsScreen() {
    }

    /** Cloth Config needs a fresh builder each time the screen opens. */
    static Screen create(Screen parent) {
        Config config = RedThread.config();
        Config defaults = new Config();
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable("redthread.config.title"))
                .setSavingRunnable(config::save);
        ConfigEntryBuilder entries = builder.entryBuilder();
        ConfigCategory trail = builder.getOrCreateCategory(Component.translatable("redthread.config.category.trail"));

        trail.addEntry(entries.startDoubleField(label("pointSpacing"), config.pointSpacing)
                .setMin(Config.MIN_POINT_SPACING).setMax(Config.MAX_POINT_SPACING)
                .setDefaultValue(defaults.pointSpacing).setTooltip(tooltip("pointSpacing"))
                .setSaveConsumer(v -> config.pointSpacing = v).build());
        trail.addEntry(entries.startDoubleField(label("renderDistance"), config.renderDistance)
                .setMin(Config.MIN_RENDER_DISTANCE).setMax(Config.MAX_RENDER_DISTANCE)
                .setDefaultValue(defaults.renderDistance).setTooltip(tooltip("renderDistance"))
                .setSaveConsumer(v -> config.renderDistance = v).build());
        trail.addEntry(entries.startBooleanToggle(label("renderThroughWalls"), config.renderThroughWalls)
                .setDefaultValue(defaults.renderThroughWalls).setTooltip(tooltip("renderThroughWalls"))
                .setSaveConsumer(v -> config.renderThroughWalls = v).build());
        trail.addEntry(entries.startFloatField(label("lineWidth"), config.lineWidth)
                .setMin(Config.MIN_LINE_WIDTH).setMax(Config.MAX_LINE_WIDTH)
                .setDefaultValue(defaults.lineWidth).setTooltip(tooltip("lineWidth"))
                .setSaveConsumer(v -> config.lineWidth = v).build());
        trail.addEntry(entries.startIntSlider(label("arrowEvery"), config.arrowEvery, 1, Config.MAX_ARROW_EVERY)
                .setDefaultValue(defaults.arrowEvery).setTooltip(tooltip("arrowEvery"))
                .setSaveConsumer(v -> config.arrowEvery = v).build());
        trail.addEntry(entries.startColorField(label("arrowColor"), rgb(config.arrowColor))
                .setDefaultValue(rgb(defaults.arrowColor)).setTooltip(tooltip("arrowColor"))
                .setSaveConsumer(v -> config.arrowColor = String.format(Locale.ROOT, "#%06X", v & 0xFFFFFF)).build());
        trail.addEntry(entries.startBooleanToggle(label("showLabels"), config.showLabels)
                .setDefaultValue(defaults.showLabels).setTooltip(tooltip("showLabels"))
                .setSaveConsumer(v -> config.showLabels = v).build());
        return builder.build();
    }

    private static int rgb(String hex) {
        return Config.argb(hex, 0xFFFFD000) & 0xFFFFFF;
    }

    private static Component label(String key) {
        return Component.translatable("redthread.config." + key);
    }

    private static Component tooltip(String key) {
        return Component.translatable("redthread.config." + key + ".tooltip");
    }
}
