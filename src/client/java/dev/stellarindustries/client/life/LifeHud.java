package dev.stellarindustries.client.life;

import dev.stellarindustries.client.anim.DeathScene;
import dev.stellarindustries.client.anim.FirstStep;
import dev.stellarindustries.client.flight.ClientFlight;
import dev.stellarindustries.client.flight.Voyage;
import dev.stellarindustries.client.ui.Kit;
import dev.stellarindustries.client.ui.Pixels;
import dev.stellarindustries.core.life.Vitals;
import dev.stellarindustries.core.math.Ease;
import dev.stellarindustries.flight.ShipMark;
import dev.stellarindustries.life.Gear;
import dev.stellarindustries.life.Life;
import dev.stellarindustries.world.Places;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Breath in bottles over the food, warmth over the hearts, and a strip that shows where the ship stands. And the helmet around one's view. */
public final class LifeHud implements HudElement {
    private static final String GUI = "gui.stellar_industries.life.";
    private double shown, seconds, warmth = 1, time, helmet;

    public static String clock(int s) {
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        if (Voyage.covers()) { // the strip of the flight has the picture to itself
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
        boolean flying = ClientFlight.flying() != null, dead = p.isDeadOrDying() || DeathScene.playing() || FirstStep.playing();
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
            if (game.gameMode != null && game.gameMode.canHurtPlayer()) {
                bottles(g, game.font, life, gear, Ease.smooth(shown));
                warmth(g, p, life, Ease.smooth(shown));
            }
            if (ship(p) != null) {
                way(g, game.font, p, ship(p), partial, Ease.smooth(shown));
            }
        }
    }

    /** Ten small bottles are what one has with one, and beside them stands how long it lasts. */
    private void bottles(GuiGraphicsExtractor g, Font font, Life life, Gear gear, double a) {
        int right = g.guiWidth() / 2 + 91, y = g.guiHeight() - 49 + (int) Math.round(6 * (1 - a)), size = gear.whole();
        if (a < 0.5) {
            return;
        }
        double full = size == 0 ? 0 : 10.0 * gear.oxygen() / size;
        boolean little = gear.oxygen() < 60, blink = little && time % 10 < 5;
        for (int i = 0; i < 10; i++) {
            Kit.flask(g, right - 9 - i * 8, y - (blink && i == (int) (time / 2 % 10) ? 1 : 0), Math.clamp(full - i, 0, 1), (int) Math.floor(full) == i && gear.oxygen() > 0, time);
        }
        boolean ever = life.seconds() >= Vitals.LONG;
        if (!ever) { // in a room with air nothing runs out
            int rgb = life.seconds() < 60 ? blink ? 0xFFFFFF : Kit.RED : life.seconds() < 300 ? Kit.AMBER : Kit.SKY;
            Kit.right(g, font, Component.literal(clock((int) Math.round(seconds))), right - 84, y + 1, rgb, a, true);
        }
    }

    /** A thermometer over the hearts, and over the armour if there is any. */
    private void warmth(GuiGraphicsExtractor g, Player p, Life life, double a) {
        if (a < 0.5) {
            return;
        }
        int rows = (int) Math.ceil((p.getMaxHealth() + p.getAbsorptionAmount()) / 20), up = (rows - 1) * Math.max(10 - (rows - 2), 3) + (p.getArmorValue() > 0 ? 10 : 0);
        int x = g.guiWidth() / 2 - 91, y = g.guiHeight() - 49 - up;
        boolean hot = life.threat() == Vitals.Threat.HEAT, cold = warmth < 0.3 && !hot, sun = life.lit() && life.celsius() > 20;
        int fluid = cold ? 0x6FB4FF : 0xFF5A2A, high = (int) Math.round(1 + 5 * warmth);
        Kit.box(g, x + 1, y - 1, 5, 9, 0);
        Kit.box(g, x + 2, y, 3, 6, 0xE8E8E8);
        Kit.box(g, x + 3, y + 6 - high, 1, high, fluid);
        Kit.box(g, x, y + 5, 7, 4, 0);
        Kit.box(g, x + 1, y + 5, 5, 3, fluid);
        Kit.bar(g, x + 12, y + 2, 60, 4, warmth, cold ? Kit.COLD : Kit.HEAT, 6, sun || cold ? time : 0);
    }

    private static BlockPos ship(Player p) {
        ShipMark m = ShipMark.of(p);
        return m != null && m.level().equals(p.level().dimension()) ? m.at() : null;
    }

    /** Whether the strip takes the place of the one for experience. */
    public static boolean guides(Player p) {
        return p != null && Places.airless(p.level().dimension()) && ClientFlight.get() == null && !Voyage.covers() && ship(p) != null;
    }

    /** Where the ship stands, as the game shows other players: on a strip, left and right of where one looks. */
    private void way(GuiGraphicsExtractor g, Font font, Player p, BlockPos ship, float partial, double a) {
        int x = g.guiWidth() / 2 - 91, y = g.guiHeight() - 29;
        Vec3 to = Vec3.atBottomCenterOf(ship).subtract(p.getPosition(partial));
        double far = to.horizontalDistance(), turn = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-to.x, to.z)) - p.getViewYRot(partial)), at = 91 + 86 * Math.clamp(turn / 60, -1, 1);
        Kit.box(g, x, y, 182, 5, 0);
        Kit.box(g, x + 1, y + 1, 180, 3, 0x2B3B2B);
        for (int i = 0; i < 18; i++) {
            Kit.box(g, x + 6 + i * 10, y + 1, 1, 3, 0x6FBF6F);
        }
        int s = x + (int) Math.round(at), side = turn > 60 ? 1 : turn < -60 ? -1 : 0;
        Kit.box(g, s - 3, y - 1, 7, 7, 0);
        Kit.box(g, s - 2, y, 5, 5, 0xFF8A2A);
        Kit.box(g, s - 1, y + 1, 3, 3, 0xFFFFFF);
        for (int i = 0; side != 0 && i < 3; i++) { // behind one: turn this way
            Kit.box(g, s + side * (7 - i) + (time % 20 < 10 ? 0 : side), y + 2 - i, 1, 1 + 2 * i, 0xFF8A2A);
        }
        if (far > 12) {
            Kit.middle(g, font, Component.translatable("flight.stellar_industries.m", Math.round(far)), g.guiWidth() / 2, g.guiHeight() - 61 - (p.getArmorValue() > 0 ? 4 : 0), 0xFFB878, a * Ease.clamp01((far - 12) / 10), true);
        }
    }

    private void danger(GuiGraphicsExtractor g, Life life) {
        int w = g.guiWidth(), h = g.guiHeight();
        boolean hot = life.threat() == Vitals.Threat.HEAT;
        double cold = hot ? 0 : Ease.ramp(0.75, 0, warmth), gasp = Ease.ramp(0.9, 0, life.breath());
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
        if (hot && warmth < 0.75) { // the air in the helmet shimmers
            double red = Ease.ramp(0.75, 0, warmth) * (0.8 + 0.2 * Math.sin(time * 0.2));
            for (int i = 0; i < 12; i++) {
                int d = (int) (Math.min(w, h) * 0.3 * (1 - i / 12.0)), c = Pixels.alpha(0xFF5A1E, 0.07 * red);
                g.fill(0, 0, w, d, c);
                g.fill(0, h - d, w, h, c);
                g.fill(0, d, d, h - d, c);
                g.fill(w - d, d, w, h - d, c);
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
            Component say = Component.translatable(GUI + (life.breath() < 0.98 ? suit ? "no_oxygen" : "no_suit" : life.threat() == Vitals.Threat.HEAT ? "hot" : "cold"));
            Font font = Minecraft.getInstance().font;
            Kit.middle(g, font, say, w / 2, h / 2 + 30, Kit.RED, 0.75 + 0.25 * Math.sin(time * 0.4), true);
        }
    }

    /** The rim of the helmet: rounded corners, a light seam, and a breath on the glass that comes and goes. */
    private void helmet(GuiGraphicsExtractor g, double a) {
        if (a < 0.02) {
            return;
        }
        int w = g.guiWidth(), h = g.guiHeight(), step = 3;
        for (int y = 0; y < h; y += step) {
            double v = Math.abs((y + step / 2.0) / h * 2 - 1), k = 1 - Math.pow(1 - Math.pow(v, 5), 1 / 5.0);
            int side = (int) Math.round((w * 0.004 + w * 0.2 * k) * a), dark = Pixels.alpha(0x14181E, 0.92 * a), rim = Pixels.alpha(0x59636D, 0.85 * a);
            g.fill(0, y, side, y + step, dark);
            g.fill(w - side, y, w, y + step, dark);
            g.fill(side, y, side + 2, y + step, rim);
            g.fill(w - side - 2, y, w - side, y + step, rim);
        }
        double mist = Math.pow(Math.max(0, Math.sin(time * Math.PI * 2 / 70)), 3);
        for (int i = 0; i < 7; i++) {
            int half = (int) (w * 0.16 * (1 - i / 9.0)), top = h - 74 - i * 4;
            g.fill(w / 2 - half, top, w / 2 + half, h - 40, Pixels.alpha(0xDDEBF2, 0.018 * mist * a));
        }
        for (int i = 0; i < 26; i++) { // a glint on the glass
            int x = (int) (w * 0.12) + i * 2, y = (int) (h * 0.3) - i * 2;
            g.fill(x, y, x + 3, y + 2, Pixels.alpha(0xFFFFFF, 0.05 * a));
            g.fill(x + 12, y + 2, x + 14, y + 4, Pixels.alpha(0xFFFFFF, 0.035 * a));
        }
    }
}
