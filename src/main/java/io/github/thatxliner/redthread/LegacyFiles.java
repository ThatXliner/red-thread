package io.github.thatxliner.redthread;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Brings files over from when this mod was called Breadcrumbs (2.0.0 and 2.1.0). */
final class LegacyFiles {
    private static final Logger LOG = LoggerFactory.getLogger("redthread");

    private LegacyFiles() {
    }

    static void migrate(Path gameDir, Path configDir) {
        // Only this mod stored trails here, so the folder moves.
        move(gameDir.resolve("breadcrumbs"), gameDir.resolve("redthread"));
        // PurelyAndy's Breadcrumbs uses the same config name, so leave the original in place.
        Path oldConfig = configDir.resolve("breadcrumbs.json");
        Path newConfig = configDir.resolve("redthread.json");
        if (Files.isRegularFile(oldConfig) && !Files.exists(newConfig)) {
            try {
                Files.copy(oldConfig, newConfig);
            } catch (IOException e) {
                LOG.warn("Could not copy {} to {}: {}", oldConfig, newConfig, e.toString());
            }
        }
    }

    private static void move(Path from, Path to) {
        if (!Files.isDirectory(from) || Files.exists(to)) {
            return;
        }
        try {
            Files.move(from, to);
            LOG.info("Moved saved trails from {} to {}", from, to);
        } catch (IOException e) {
            LOG.error("Could not move {} to {}; trails stay in the old folder until this works", from, to, e);
        }
    }
}
