package io.github.thatxliner.redthread;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BadgeTest {
    @Test
    void initials() {
        assertEquals("I", Badge.initials("Into the cave"));
        assertEquals("D", Badge.initials("  diamond vein"));
        assertEquals("12", Badge.initials("Trail 12"));
        assertEquals("3", Badge.initials("Trail 3"));
        assertEquals("C", Badge.initials("Cave 3"));
        assertEquals("?", Badge.initials(" "));
    }
}
