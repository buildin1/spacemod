package dev.stellarindustries.client.journal;

import dev.stellarindustries.client.ui.Pixels;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The face of Number Seven: an old satellite with one eye, two panels and an antenna. */
final class Seven {
    private Seven() {
    }

    /** Twenty by fourteen squares of {@code u} pixels. @param talks how much it says right now, 0 to 1 */
    static void draw(GuiGraphicsExtractor g, int x, int y, int u, double time, double talks, double a) {
        int bob = (int) Math.round(Math.sin(time * 0.08) * 0.6 * u);
        y += bob;
        double open = time % 90 < 4 ? 0 : 1; // it blinks
        for (int k = 0; k < 2; k++) { // panels, folding a little
            int px = k == 0 ? 0 : 14, fold = (int) Math.round(Math.sin(time * 0.05 + k) * 0.5);
            box(g, x, y, u, px, 5 + fold, 6, 6, 0x1B3A5C, a);
            box(g, x, y, u, px + 1, 6 + fold, 2, 2, 0x3F7FB8, a);
            box(g, x, y, u, px + 3, 8 + fold, 2, 2, 0x3F7FB8, a);
            box(g, x, y, u, px, 5 + fold, 6, 1, 0x8FA3B3, a);
        }
        box(g, x, y, u, 6, 3, 8, 10, 0xC9CED3, a);
        box(g, x, y, u, 6, 12, 8, 1, 0x7D858C, a);
        box(g, x, y, u, 6, 3, 8, 1, 0xF0F3F5, a);
        box(g, x, y, u, 6, 4, 1, 1, 0xD9622B, a);
        box(g, x, y, u, 7, 5, 6, 5, 0x10202C, a); // its eye
        int look = (int) Math.round(Math.sin(time * 0.021) * 1.4);
        if (open > 0) {
            box(g, x, y, u, 9 + look, 6, 2, 3, 0x7FE4FF, a);
            box(g, x, y, u, 9 + look, 6, 1, 1, 0xFFFFFF, a);
        } else {
            box(g, x, y, u, 8, 7, 4, 1, 0x4FC3E8, a);
        }
        for (int i = 0; i < 4; i++) { // its mouth is a row of lights
            double lit = talks * Math.max(0, Math.sin(time * 1.3 + i * 1.9));
            box(g, x, y, u, 8 + i, 11, 1, 1, lit > 0.4 ? 0xFFB347 : 0x5A646E, a);
        }
        box(g, x, y, u, 10, 0, 1, 3, 0x9AA3AB, a);
        box(g, x, y, u, 9, 0, 3, 1, Math.sin(time * 0.25) > 0.3 ? 0xFF6B57 : 0x7A3A32, a);
    }

    private static void box(GuiGraphicsExtractor g, int x, int y, int u, int bx, int by, int w, int h, int rgb, double a) {
        g.fill(x + bx * u, y + by * u, x + (bx + w) * u, y + (by + h) * u, Pixels.alpha(rgb, a));
    }
}
