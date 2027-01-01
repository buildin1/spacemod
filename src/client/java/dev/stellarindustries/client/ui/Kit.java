package dev.stellarindustries.client.ui;

import dev.stellarindustries.air.BottleItem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Panels, slots, bars and flasks in the game's own style: light grey, a pixel of light at the top left, a pixel of shade at the bottom right. */
public final class Kit {
    /** On a panel. */
    public static final int INK = 0x404040, FAINT = 0x6A6A6A, FINE = 0x2A7A2A, HEED = 0xA05A00, WRONG = 0xA02020, WATER = 0x1C6F9C;
    /** Over the world, always with a shadow. */
    public static final int WHITE = 0xFFFFFF, PALE = 0xA8B4BC, YES = 0x80FF80, AMBER = 0xFFB347, RED = 0xFF6B57, SKY = 0x9FE2FB;
    /** Three steps of a colour and the trough behind it, for {@link #bar}. */
    public static final int[] OXYGEN = {0x1A5F88, 0x2F9FD8, 0x9FE2FB, 0x2A2A2A}, FUEL = {0x3A7A0A, 0x8EE01A, 0xDCFF8A, 0x20300A}, HEAT = {0x8A4A10, 0xFFA63A, 0xFFE0A0, 0x1A2A44}, COLD = {0x2A5A9A, 0x6FB4FF, 0xD6ECFF, 0x1A2A44},
            WAY = {0x174A6A, 0x2F86BD, 0x9FE2FB, 0x1A2230}, LOW = {0x7A1A10, 0xE0402A, 0xFFB09A, 0x3A1410}, WORK = {0x2A8A2A, 0x3FBF3F, 0x9BF09B, 0x373737};

    private Kit() {
    }

    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb) {
        if (w > 0 && h > 0) {
            g.fill(x, y, x + w, y + h, 0xFF000000 | rgb);
        }
    }

    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int rgb, double a) {
        if (w > 0 && h > 0 && a > 0.004) {
            g.fill(x, y, x + w, y + h, Pixels.alpha(rgb, a));
        }
    }

    /** The frame of every window of the game. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        box(g, x + 2, y, w - 4, h, 0);
        box(g, x, y + 2, w, h - 4, 0);
        box(g, x + 1, y + 1, w - 2, h - 2, 0);
        box(g, x + 1, y + 2, w - 2, h - 4, 0xC6C6C6);
        box(g, x + 2, y + 1, w - 4, h - 2, 0xC6C6C6);
        box(g, x + 2, y + 1, w - 5, 2, 0xFFFFFF);
        box(g, x + 1, y + 2, 2, h - 5, 0xFFFFFF);
        box(g, x + 3, y + 3, 1, 1, 0xFFFFFF);
        box(g, x + 3, y + h - 3, w - 5, 2, 0x555555);
        box(g, x + w - 3, y + 3, 2, h - 5, 0x555555);
        box(g, x + w - 4, y + h - 4, 1, 1, 0x555555);
    }

    /** Something let into a panel: dark at the top left, light at the bottom right. */
    public static void sunk(GuiGraphicsExtractor g, int x, int y, int w, int h, int inside) {
        box(g, x - 1, y - 1, w + 1, h + 1, 0x373737);
        box(g, x, y, w + 1, h + 1, 0xFFFFFF);
        box(g, x + w, y - 1, 1, 1, 0x8B8B8B);
        box(g, x - 1, y + h, 1, 1, 0x8B8B8B);
        box(g, x, y, w, h, inside);
    }

    /** A slot for an item whose picture stands at this place. */
    public static void slot(GuiGraphicsExtractor g, int x, int y) {
        sunk(g, x, y, 16, 16, 0x8B8B8B);
    }

    /** The larger slot that something comes out of. */
    public static void result(GuiGraphicsExtractor g, int x, int y) {
        sunk(g, x - 4, y - 4, 24, 24, 0x8B8B8B);
    }

    /** A button of the game's kind, grey, or orange as far as it is pressed. */
    public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean live, double pressed) {
        box(g, x - 1, y - 1, w + 2, h + 2, 0);
        box(g, x, y, w, h, live ? 0x6F6F6F : 0x3C3C3C);
        box(g, x, y, w, 1, live ? 0xAAAAAA : 0x555555);
        box(g, x, y, 1, h, live ? 0xAAAAAA : 0x555555);
        box(g, x, y + h - 2, w, 2, live ? 0x4A4A4A : 0x2A2A2A);
        int f = (int) Math.round(w * Math.clamp(pressed, 0, 1));
        box(g, x, y, f, h, 0xD97A1E);
        box(g, x, y, f, 1, 0xFFC27A);
        box(g, x, y + h - 2, f, 2, 0x8A430C);
    }

    /** @param time in ticks, for the glint that runs along it, @param notches how many parts it has, 0 for none */
    public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, double v, int[] c, int notches, double time) {
        box(g, x - 1, y - 1, w + 2, h + 2, 0);
        box(g, x, y, w, h, c[3]);
        int f = (int) Math.round(w * Math.clamp(v, 0, 1));
        box(g, x, y, f, h, c[1]);
        box(g, x, y, f, 1, c[2]);
        if (h > 2) {
            box(g, x, y + h - 1, f, 1, c[0]);
        }
        if (f > 6) {
            int s = (int) (time * 1.9 % (w + 30));
            if (s < f) {
                box(g, x + s, y, Math.min(2, f - s), h, c[2]);
            }
        }
        for (int i = 1; i < notches; i++) {
            box(g, x + w * i / notches, y, 1, h, 0, 0.4);
        }
    }

    /** A tank standing upright, with waves of light going up in it. */
    public static void gauge(GuiGraphicsExtractor g, int x, int y, int w, int h, double v, int[] c, double time, double flow) {
        sunk(g, x, y, w, h, 0x2A2A2A);
        int f = (int) Math.round(h * Math.clamp(v, 0, 1)), run = (int) Math.floor(time * 0.3);
        for (int i = 0; i < f; i++) {
            box(g, x, y + h - 1 - i, w, 1, flow > 0.4 && Math.floorMod(i - run, 6) == 0 ? c[2] : c[1]);
        }
        box(g, x, y + h - f, w, f > 0 ? 1 : 0, c[2]);
        box(g, x, y + h - f, 1, f, c[2]);
        box(g, x + w - 1, y + h - f, 1, f, c[0]);
        for (int i = 1; i < 8; i++) {
            box(g, x, y + h * i / 8, i % 2 == 0 ? w * 5 / 8 : w * 3 / 8, 1, 0xA02020, 0.8);
        }
    }

    /** A small bottle, 9 by 9 like a heart. The one that is in use bubbles. */
    public static void flask(GuiGraphicsExtractor g, int x, int y, double full, boolean now, double time) {
        box(g, x + 3, y, 3, 1, 0);
        box(g, x + 2, y + 1, 5, 1, 0);
        box(g, x + 3, y + 1, 3, 1, 0xC9D2D6);
        box(g, x + 1, y + 2, 7, 7, 0);
        box(g, x + 2, y + 3, 5, 5, 0x1A2C3A);
        int f = (int) Math.ceil(5 * Math.clamp(full, 0, 1) - 0.05);
        box(g, x + 2, y + 8 - f, 5, f, 0x2F9FD8);
        box(g, x + 2, y + 8 - f, 5, f > 0 ? 1 : 0, 0x9FE2FB);
        box(g, x + 2, y + 8 - f, 1, f, 0x6CC8EE);
        if (now) {
            double q = time * 0.08;
            box(g, x + 3 + (int) (Math.floor(q) % 3), y + 7 - (int) ((q - Math.floor(q)) * 9), 1, 1, 0xDFF6FF);
        }
    }

    /** A tick or a cross of nine pixels, green or red, with a dark edge. */
    public static void mark(GuiGraphicsExtractor g, int x, int y, boolean fine, double a) {
        for (int k = 0; k < 8; k++) {
            int px = x + k, py = fine ? y + (k < 3 ? 3 + k : 8 - k) : y + k;
            box(g, px, py, 1, 3, 0x000000, 0.7 * a);
            box(g, px, py, 1, 2, fine ? 0x55FF55 : 0xFF5544, a);
            if (!fine) {
                box(g, px, y + 7 - k, 1, 3, 0x000000, 0.7 * a);
                box(g, px, y + 7 - k, 1, 2, 0xFF5544, a);
            }
        }
    }

    public static void warn(GuiGraphicsExtractor g, int x, int y, double a) {
        box(g, x + 2, y - 1, 4, 11, 0x5A3A00, a);
        box(g, x + 3, y, 2, 6, 0xFFC61A, a);
        box(g, x + 3, y + 7, 2, 2, 0xFFC61A, a);
    }

    public static void middle(GuiGraphicsExtractor g, Font font, Component text, int cx, int y, int rgb, double a, boolean shadow) {
        if (a > 0.03) {
            g.text(font, text, cx - font.width(text) / 2, y, Pixels.alpha(rgb, a), shadow);
        }
    }

    public static void right(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int rgb, double a, boolean shadow) {
        if (a > 0.03) {
            g.text(font, text, x - font.width(text), y, Pixels.alpha(rgb, a), shadow);
        }
    }

    public static double share(ItemStack bottle) {
        return bottle.getItem() instanceof BottleItem b ? BottleItem.level(bottle) / (double) b.size() : 0;
    }
}
