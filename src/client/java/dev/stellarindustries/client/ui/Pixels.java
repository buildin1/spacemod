package dev.stellarindustries.client.ui;

import dev.stellarindustries.core.flight.Body;
import dev.stellarindustries.core.math.Ease;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small things drawn from rectangles, so that they stay sharp at every size of the interface. */
public final class Pixels {
    private Pixels() {
    }

    public static int alpha(int rgb, double a) {
        return (int) Math.round(Math.clamp(a, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
    }

    /** The width of {@link #rolling}. */
    public static int rollingWidth(double value) {
        int digits = wheels(value);
        return digits * 6 + (digits - 1) / 3 * 3;
    }

    /** One more in time for the next power of ten, still blank then. */
    private static int wheels(double value) {
        return (int) Math.floor(Math.log10(Math.floor(Math.max(0, value)) + 1) + 1e-9) + 1;
    }

    /** A number on small wheels, like the mileage of a car: a wheel turns on while the one to its right passes nine. */
    public static void rolling(GuiGraphicsExtractor g, Font font, double value, int x, int y, int rgb, double alpha) {
        rolling(g, font, value, x, y, rgb, alpha, false);
    }

    public static void rolling(GuiGraphicsExtractor g, Font font, double value, int x, int y, int rgb, double alpha, boolean shadow) {
        value = Math.max(0, value);
        int width = rollingWidth(value), at = x + width, c = alpha(rgb, alpha);
        int digits = wheels(value);
        g.enableScissor(x - 1, y - 1, x + width + 1, y + 10);
        double place = 1;
        for (int k = 0; k < digits; k++, place *= 10) {
            if (k > 0 && k % 3 == 0) {
                at -= 3;
                g.text(font, ",", at + 1, y, c, shadow);
            }
            at -= 6;
            double turned = value / place, part = turned - Math.floor(turned), step = k == 0 ? part : Math.max(0, part * place - place + 1);
            int digit = (int) (Math.floor(turned) % 10), up = (int) Math.round(Ease.smooth(step) * 10);
            if (k == 0 || turned >= 1) {
                g.text(font, String.valueOf(digit), at, y - up, c, shadow);
            }
            if (up > 0) {
                g.text(font, String.valueOf((digit + 1) % 10), at, y + 10 - up, c, shadow);
            }
        }
        g.disableScissor();
    }

    /** A round planet, lit from the upper left. {@code cells} is its radius in squares of {@code size} pixels. */
    public static void planet(GuiGraphicsExtractor g, int cx, int cy, int cells, int size, Body body, double alpha) {
        for (int y = -cells; y < cells; y++) {
            double half = Math.sqrt(cells * cells - (y + 0.5) * (y + 0.5));
            int from = (int) -Math.round(half), to = -from, start = from, last = 0;
            for (int x = from; x <= to; x++) {
                int c = x == to ? 0 : colour(body, (x + 0.5) / cells, (y + 0.5) / cells);
                if (x == from) {
                    last = c;
                } else if (c != last || x == to) {
                    g.fill(cx + start * size, cy + y * size, cx + x * size, cy + (y + 1) * size, alpha(last, alpha));
                    start = x;
                    last = c;
                }
            }
        }
    }

    private static int colour(Body body, double x, double y) {
        double z = Math.sqrt(Math.max(0, 1 - x * x - y * y)), light = -0.5 * x - 0.55 * y + 0.67 * z;
        double a = Math.sin(x * 5.1 + 1.3) * Math.cos(y * 4.3 - 0.6) + 0.55 * Math.sin(x * 9.7 - y * 7.9) + 0.3 * Math.sin(y * 15 + x * 6);
        int shade = light > 0.55 ? 3 : light > 0.2 ? 2 : light > -0.1 ? 1 : 0;
        if (body == Body.MOON) {
            int[] sea = {0x23252B, 0x4D4F56, 0x6C6E74, 0x808186}, high = {0x34363B, 0x74767A, 0xA6A6A5, 0xC9C8C4};
            return a > 0.45 ? sea[shade] : high[shade];
        }
        int[] water = {0x0A1530, 0x14376B, 0x2563A8, 0x3F8AD0}, land = {0x10231A, 0x24552F, 0x3F8244, 0x62A857}, ice = {0x3A4250, 0x8894A6, 0xC6D2DE, 0xF2F7FB};
        return Math.abs(y) > 0.84 ? ice[shade] : a > 0.35 ? land[shade] : water[shade];
    }

    /** A station that crosses in front of its body, wings and all. */
    static void station(GuiGraphicsExtractor g, int cx, int cy, double time, double alpha) {
        int x = cx + (int) Math.round(Math.cos(time * 0.02) * 9), y = cy - 5;
        g.fill(x - 5, y, x + 6, y + 1, alpha(0x4FC3E8, alpha));
        g.fill(x - 5, y - 1, x - 2, y + 2, alpha(0x2D6FA8, alpha));
        g.fill(x + 3, y - 1, x + 6, y + 2, alpha(0x2D6FA8, alpha));
        g.fill(x - 1, y - 2, x + 2, y + 3, alpha(0xE8ECEF, alpha));
        g.fill(x, y - 3, x + 1, y - 2, alpha(Math.sin(time * 0.2) > 0.4 ? 0xFF6B57 : 0x9AA3AB, alpha));
    }

    /** The rocket seen from the side, nose along one of 16 directions, 7 pixels long. */
    public static void ship(GuiGraphicsExtractor g, double x, double y, double angle, int size, double thrust, double alpha) {
        double c = Math.cos(angle), s = Math.sin(angle);
        for (int i = -5; i <= 3; i++) {
            if (i < -3 && (thrust < 0.05 || i == -5 && thrust < 0.5)) {
                continue;
            }
            int wide = i == 3 ? 0 : i == -3 || i == -2 ? 2 : i < -3 ? 0 : 1;
            for (int j = -wide; j <= wide; j++) {
                int rgb = i < -3 ? (i == -4 ? 0xFFD35A : 0xFF8A2A) : i >= 2 || Math.abs(j) == 2 ? 0xE0692F : i == 1 && j == 0 ? 0x62BEE0 : 0xE8ECEF;
                int px = (int) Math.round(x + (i * c - j * s) * size), py = (int) Math.round(y + (i * s + j * c) * size);
                g.fill(px, py, px + size, py + size, alpha(rgb, alpha));
            }
        }
    }
}
