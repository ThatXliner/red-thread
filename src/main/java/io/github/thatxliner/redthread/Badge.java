package io.github.thatxliner.redthread;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A trail's marker: a square in its color holding one or two characters, used in the world and in the menu. */
final class Badge {
    static final int SIZE = 13;
    private static final Pattern TRAILING_NUMBER = Pattern.compile(".*?(\\d{1,2})$");
    private static final int BORDER = 0xC0000000;
    private static final int RECORDING = 0xFFFF3B3B;

    private Badge() {
    }

    /** "Into the cave" gives "I", "Trail 12" gives "12", "" gives "?". */
    static String initials(String name) {
        String trimmed = name.strip();
        if (trimmed.isEmpty()) {
            return "?";
        }
        Matcher m = TRAILING_NUMBER.matcher(trimmed);
        if (m.matches() && trimmed.toLowerCase(Locale.ROOT).startsWith("trail")) {
            return m.group(1);
        }
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
    }

    /** Draws the badge with its top-left corner at x, y. */
    static void draw(GuiGraphicsExtractor g, Font font, int x, int y, int color, String initials, boolean recording, boolean dimmed) {
        int fill = dimmed ? (color & 0x00FFFFFF) | 0x60000000 : (color & 0x00FFFFFF) | 0xE0000000;
        g.fill(x - 1, y - 1, x + SIZE + 1, y + SIZE + 1, BORDER);
        g.fill(x, y, x + SIZE, y + SIZE, fill);
        int textX = x + (SIZE - font.width(initials)) / 2 + 1;
        g.text(font, initials, textX, y + (SIZE - 8) / 2 + 1, dimmed ? 0xFFB0B0B0 : 0xFFFFFFFF, true);
        if (recording) {
            g.fill(x + SIZE - 3, y - 1, x + SIZE + 1, y + 3, BORDER);
            g.fill(x + SIZE - 2, y, x + SIZE, y + 2, RECORDING);
        }
    }
}
