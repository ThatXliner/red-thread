package io.github.thatxliner.redthread;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LegacyFilesTest {
    @TempDir
    Path game;

    @Test
    void trailsFromTheBreadcrumbsNameAreKept() throws Exception {
        Path config = game.resolve("config");
        Files.createDirectories(game.resolve("breadcrumbs/server_smp/minecraft_overworld"));
        Files.writeString(game.resolve("breadcrumbs/server_smp/minecraft_overworld/1.bct"), "points");
        Files.createDirectories(config);
        Files.writeString(config.resolve("breadcrumbs.json"), "{\"renderDistance\": 96}");

        LegacyFiles.migrate(game, config);
        LegacyFiles.migrate(game, config);

        assertEquals("points", Files.readString(game.resolve("redthread/server_smp/minecraft_overworld/1.bct")));
        assertFalse(Files.exists(game.resolve("breadcrumbs")));
        assertEquals("{\"renderDistance\": 96}", Files.readString(config.resolve("redthread.json")));
        assertTrue(Files.exists(config.resolve("breadcrumbs.json")), "PurelyAndy's mod may still use this file");
        assertEquals(96, Config.load(config.resolve("redthread.json")).renderDistance);
    }

    @Test
    void neverOverwritesAnExistingRedThreadFolder() throws Exception {
        Files.createDirectories(game.resolve("breadcrumbs/a"));
        Files.createDirectories(game.resolve("redthread/b"));

        LegacyFiles.migrate(game, game.resolve("config"));

        assertTrue(Files.exists(game.resolve("breadcrumbs/a")));
        assertTrue(Files.exists(game.resolve("redthread/b")));
        assertFalse(Files.exists(game.resolve("redthread/a")));
    }
}
