package dev.stellarindustries.client.life;

import dev.stellarindustries.air.BottleItem;
import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.client.ui.WindowScreen;
import dev.stellarindustries.core.life.Vitals;
import dev.stellarindustries.core.life.Vitals.Threat;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** One number, how long one can stay, with what it hangs on beside it. And the helmet around one's view. */
public final class LifeHud implements HudElement {
    private static final int EDGE = WindowScreen.EDGE, TEXT = WindowScreen.TEXT, QUIET = WindowScreen.QUIET, WARM = WindowScreen.WARM, BAD = WindowScreen.BAD, GOOD = WindowScreen.GOOD, PANEL = WindowScreen.PANEL;
    private static final String GUI = "gui.stellar_industries.life.";
    private double shown, seconds, warmth = 1, time, helmet;

    public static String clock(int s) {
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        if (ClientFlight.underway()) { // the strip of the flight has the picture to itself
            return;
        }
        Minecraft game = Minecraft.getInstance();
        Player p = game.player;
        if (p == null) {
            shown = helmet = 0;
            return;
        }
        double ticks = Math.min(4, g.deltaTracker().getRealtimeDeltaTicks());
        time += ticks;
        Life life = Life.of(p);
        Gear gear = Gear.of(p);
        boolean flying = ClientFlight.flying() != null, dead = p.isDeadOrDying() || DeathScene.playing();
        float partial = g.deltaTracker().getGameTimeDeltaPartialTick(false);
        warmth += (life.warmth() - warmth) * (1 - Math.exp(-ticks * 0.12));
        boolean inHelmet = gear.closed() && Places.airless(p.level().dimension()) && !flying && !dead && game.options.getCameraType().isFirstPerson();
        helmet = Math.clamp(helmet + ticks * (inHelmet ? 0.1 : -0.2), 0, 1);
        if (helmet > 0.01) {
            helmet(g, Ease.smooth(helmet) * (1 - Math.clamp(Suits.visor(p, partial), 0, 1)));
        }
        if (life.outside() && !dead) {
            danger(g, life);
        }
        boolean on = Places.airless(p.level().dimension()) && !flying && !dead && !p.isSpectator();
        shown = Math.clamp(shown + (on ? ticks : -ticks) / 8, 0, 1);
        if (shown > 0.01) {
            if (Math.abs(life.seconds() - seconds) > 4) {
                seconds += (life.seconds() - seconds) * (1 - Math.exp(-ticks * 0.3));
            } else {
                seconds = life.seconds();
            }
            panel(g, game.font, life, gear, Ease.smooth(shown));
        }
    }

    private void panel(GuiGraphicsExtractor g, Font font, Life life, Gear gear, double a) {
        int w = 114, h = 47, x = g.guiWidth() - w - 4 + (int) Math.round(40 * (1 - a)), y = g.guiHeight() - h - 8;
        boolean ever = life.seconds() >= Vitals.LONG;
        int colour = ever ? GOOD : life.seconds() < 60 ? BAD : life.seconds() < 300 ? WARM : TEXT;
        double beat = life.seconds() < 60 && !ever ? 0.6 + 0.4 * Math.cos(time * 0.5) : 1;
        g.fill(x, y, x + w, y + h, Pixels.alpha(PANEL, 0.72 * a));
        g.fill(x, y, x + 2, y + h, Pixels.alpha(colour, a * beat));
        g.text(font, Component.translatable(GUI + (ever ? "ever" : "left")), x + 8, y + 5, Pixels.alpha(QUIET, a), false);
        String degrees = life.celsius() + "°C";
        g.text(font, degrees, x + w - 5 - font.width(degrees), y + 5, Pixels.alpha(life.lit() ? WARM : life.celsius() < -50 ? 0x9FC8FF : QUIET, a), false);
        icon(g, x + 8, y + 18, life.threat(), colour, a * beat);
        g.pose().pushMatrix();
        g.pose().translate(x + 24, y + 17);
        g.pose().scale(1.7f, 1.7f);
        g.text(font, ever ? "∞" : clock((int) Math.round(seconds)), 0, 0, Pixels.alpha(colour, a * beat), false);
        g.pose().popMatrix();
        for (int i = 1; i <= 2; i++) { // the bottles
            ItemStack s = gear.get(i);
            int bx = x + 8 + (i - 1) * 36, size = s.getItem() instanceof BottleItem b ? b.size() : 0, level = BottleItem.level(s);
            g.fill(bx, y + 37, bx + 32, y + 41, Pixels.alpha(QUIET, (size > 0 ? 0.3 : 0.1) * a));
            if (size > 0 && level > 0) {
                g.fill(bx, y + 37, bx + Math.max(1, 32 * level / size), y + 41, Pixels.alpha(level * 5 < size ? BAD : EDGE, a));
            }
        }
        g.fill(x + 80, y + 37, x + 109, y + 41, Pixels.alpha(QUIET, 0.3 * a));
        g.fill(x + 80, y + 37, x + 80 + (int) Math.round(29 * warmth), y + 41, Pixels.alpha(warmth < 0.3 ? 0x7FB8FF : WARM, a));
    }

    /** Shapes that differ, not only colours: a bottle, a snowflake, a tick. */
    private static void icon(GuiGraphicsExtractor g, int x, int y, Threat threat, int rgb, double a) {
        String[] rows = switch (threat) {
            case SUFFOCATION -> new String[]{"   ##   ", "   ##   ", "  ####  ", " ###### ", " #    # ", " #    # ", " ###### ", " ###### ", " ###### "};
            case COLD -> new String[]{"    #    ", "  # # #  ", "   ###   ", " #  #  # ", "#########", " #  #  # ", "   ###   ", "  # # #  ", "    #    "};
            case NONE -> new String[]{"        ", "       #", "      ##", "     ## ", "#   ##  ", "## ##   ", " ###    ", "  #     "};
        };
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < rows[j].length(); i++) {
                if (rows[j].charAt(i) == '#') {
                    g.fill(x + i, y + j, x + i + 1, y + j + 1, Pixels.alpha(rgb, a));
                }
            }
        }
    }

    private void danger(GuiGraphicsExtractor g, Life life) {
        int w = g.guiWidth(), h = g.guiHeight();
        double cold = Ease.ramp(0.75, 0, warmth), gasp = Ease.ramp(0.9, 0, life.breath());
        if (cold > 0.01) { // frost grows in from the edges
            int cell = 7;
            for (int x = 0; x < w; x += cell) {
                for (int y = 0; y < h; y += cell) {
                    double edge = Math.min(Math.min(x, w - x) / (w * 0.5), Math.min(y, h - y) / (h * 0.5)), n = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453;
                    n -= Math.floor(n);
                    double ice = cold * 0.75 - edge - 0.22 * n;
                    if (ice > 0) {
                        g.fill(x, y, x + cell, y + cell, Pixels.alpha(n > 0.7 ? 0xFFFFFF : 0xCDE8F8, Math.min(0.75, ice * 3.2)));
                    }
                }
            }
        }
        if (gasp > 0.01) { // the view closes in
            double close = gasp * (0.75 + 0.25 * Math.sin(time * 0.35));
            for (int i = 0; i < 14; i++) {
                int dx = (int) (w * 0.5 * close * (1 - i / 14.0) * 0.7), dy = (int) (h * 0.5 * close * (1 - i / 14.0) * 0.7), c = Pixels.alpha(0x180408, 0.12);
                g.fill(0, 0, w, dy, c);
                g.fill(0, h - dy, w, h, c);
                g.fill(0, dy, dx, h - dy, c);
                g.fill(w - dx, dy, w, h - dy, c);
            }
        }
        if (life.breath() < 0.98 || life.warmth() < 0.25) {
            boolean suit = Gear.of(Minecraft.getInstance().player).closed();
            Component say = Component.translatable(GUI + (life.breath() < 0.98 ? suit ? "no_oxygen" : "no_suit" : "cold"));
            Font font = Minecraft.getInstance().font;
            int tw = font.width(say) / 2 + 8, y = h / 2 + 34;
            double a = 0.7 + 0.3 * Math.sin(time * 0.4);
            g.fill(w / 2 - tw, y - 4, w / 2 + tw, y + 12, Pixels.alpha(PANEL, 0.7));
            g.centeredText(font, say, w / 2, y, Pixels.alpha(BAD, a));
        }
    }

    /** The rim of the helmet: rounded corners, a light seam, and a breath on the glass that comes and goes. */
    private void helmet(GuiGraphicsExtractor g, double a) {
        if (a < 0.02) {
            return;
        }
        int w = g.guiWidth(), h = g.guiHeight(), step = 3;
        for (int y = 0; y < h; y += step) {
            double v = Math.abs((y + step / 2.0) / h * 2 - 1), k = 1 - Math.pow(1 - Math.pow(v, 3.4), 1 / 3.4);
            int side = (int) Math.round((w * 0.012 + w * 0.32 * k) * a);
            int dark = Pixels.alpha(0x0B0E13, 0.96 * a), rim = Pixels.alpha(0x59636D, 0.9 * a), light = Pixels.alpha(0xE0A33A, 0.5 * a);
            g.fill(0, y, side, y + step, dark);
            g.fill(w - side, y, w, y + step, dark);
            g.fill(side, y, side + 3, y + step, rim);
            g.fill(w - side - 3, y, w - side, y + step, rim);
            g.fill(side + 3, y, side + 4, y + step, light);
            g.fill(w - side - 4, y, w - side - 3, y + step, light);
        }
        double breath = Math.pow(Math.max(0, Math.sin(time * Math.PI * 2 / 70)), 3);
        for (int i = 0; i < 7; i++) {
            int half = (int) (w * 0.16 * (1 - i / 9.0)), top = h - 74 - i * 4;
            g.fill(w / 2 - half, top, w / 2 + half, h - 40, Pixels.alpha(0xDDEBF2, 0.018 * breath * a));
        }
        for (int i = 0; i < 26; i++) { // a glint on the glass
            int x = (int) (w * 0.12) + i * 2, y = (int) (h * 0.3) - i * 2;
            g.fill(x, y, x + 3, y + 2, Pixels.alpha(0xFFFFFF, 0.05 * a));
            g.fill(x + 12, y + 2, x + 14, y + 4, Pixels.alpha(0xFFFFFF, 0.035 * a));
        }
    }
}
